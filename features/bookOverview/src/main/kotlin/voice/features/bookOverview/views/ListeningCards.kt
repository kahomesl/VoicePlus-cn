package voice.features.bookOverview.views

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import voice.core.data.BookId
import voice.core.ui.generatedCoverColor
import voice.core.ui.rememberCoverColor
import voice.core.ui.sharedBookCover
import voice.features.bookOverview.overview.BookOverviewItemViewState
import voice.features.bookOverview.series.LibraryEntry
import java.text.NumberFormat
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

@Composable
internal fun CurrentListeningStrip(
  entries: List<LibraryEntry>,
  tile: @Composable (LibraryEntry, Modifier) -> Unit,
) {
  val state = rememberLazyListState()
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val cardWidth = if (entries.size == 1) maxWidth else (maxWidth * .88f).coerceAtMost(360.dp)
    val edges = if (entries.size <= 1) {
      Modifier
    } else {
      Modifier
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
            drawRect(
              Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - right, size.width),
              blendMode = BlendMode.DstIn,
            )
          }
        }
    }
    LazyRow(
      state = state,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().testTag("current-listening-strip").then(edges),
    ) {
      items(entries, key = { it.key }) { entry ->
        val depth = if (entries.size > 1 && ValueAnimator.areAnimatorsEnabled()) {
          Modifier.graphicsLayer {
            val info = state.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.key == entry.key }
            if (item != null && item.size > 0) {
              val hidden = maxOf(0, -item.offset, item.offset + item.size - info.viewportEndOffset)
              val edge = (hidden.toFloat() / item.size).coerceIn(0f, 1f)
              scaleY = 1f - edge * .10f
              scaleX = 1f - edge * .03f
              alpha = 1f - edge * .45f
            }
          }
        } else {
          Modifier
        }
        tile(entry, Modifier.width(cardWidth).padding(vertical = 3.dp).then(depth))
      }
    }
  }
}

@Composable
internal fun CurrentListeningCard(
  book: BookOverviewItemViewState,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: ((BookId) -> Unit)?,
  scope: SharedTransitionScope?,
  playing: Boolean,
) {
  val progress = book.progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
  val percent = remember(progress) { NumberFormat.getPercentInstance().format(floor(progress * 100) / 100) }
  val tint = rememberCoverColor(book.cover)?.takeIf { it.alpha > 0f } ?: generatedCoverColor(book.name)
  val chapter = book.chapterName?.takeUnless { it.isBlank() || it == book.name }
  val shape = RoundedCornerShape(24.dp)
  val jacket = RoundedCornerShape(13.dp)
  Box(
    Modifier.fillMaxWidth().clip(shape).background(tint)
      .border(.7.dp, Color.White.copy(alpha = .27f), shape)
      .combinedClickable(onClick = { onBookClick(book.id) }, onLongClick = onBookLongClick?.let { { it(book.id) } }),
  ) {
    val file = book.cover?.file
    if (file != null && Build.VERSION.SDK_INT >= 31) {
      val context = LocalContext.current
      AsyncImage(
        model = remember(file, context) { ImageRequest.Builder(context).data(file).size(128).allowHardware(false).build() },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize().graphicsLayer {
          scaleX = 1.25f
          scaleY = 1.4f
        }.blur(20.dp),
      )
    }
    Row(
      Modifier.fillMaxWidth().listeningBackdrop(tint)
        .padding(start = 10.dp, top = 9.dp, bottom = 9.dp, end = 18.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
      ListeningCover(
        book,
        Modifier.size(55.dp, 70.dp).sharedBookCover(book.id, scope).shadow(7.dp, jacket)
          .border(.7.dp, Color.White.copy(alpha = .4f), jacket),
        jacket,
      )
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          book.name,
          style = MaterialTheme.typography.titleLarge,
          fontSize = 19.sp,
          lineHeight = 24.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          maxLines = if (chapter == null) 2 else 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (chapter != null) {
          Text(
            chapter,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = .92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (playing) PlayingIndicator()
          Text(
            book.statusLabel(),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = .85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
          progress = { progress },
          modifier = Modifier.size(49.dp),
          color = Color.White,
          trackColor = Color.White.copy(alpha = .25f),
          strokeWidth = 2.25.dp,
          gapSize = 0.dp,
        )
        Text(percent, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
      }
    }
  }
}

private fun Modifier.listeningBackdrop(tint: Color): Modifier = drawWithCache {
  val ink = Color(0xFF10131C)
  val shade = lerp(tint, ink, .65f)
  val veil = Brush.horizontalGradient(
    listOf(shade.copy(alpha = .36f), shade.copy(alpha = .91f), shade.copy(alpha = .83f), shade.copy(alpha = .68f)),
  )
  val light = Brush.radialGradient(
    listOf(tint.copy(alpha = .26f), tint.copy(alpha = 0f)),
    center = Offset(size.width, 0f),
    radius = size.width.coerceAtLeast(1f) * .5f,
  )
  onDrawBehind {
    drawRect(veil)
    drawRect(light)
  }
}

/** A playback-state indicator. No microphone, visualizer permission or PCM tap. */
@Composable
private fun PlayingIndicator() {
  val phase by rememberInfiniteTransition(label = "Listening").animateFloat(
    0f,
    (2 * PI).toFloat(),
    infiniteRepeatable(tween(1250, easing = LinearEasing)),
    label = "Playing bars",
  )
  Canvas(Modifier.size(15.dp, 13.dp)) {
    repeat(4) { i ->
      val x = size.width * (i + .5f) / 4
      val half = size.height * (.26f + .15f * sin(phase * (2 + i % 2) + i * 1.7f))
      drawLine(Color.White, Offset(x, center.y - half), Offset(x, center.y + half), 2.dp.toPx(), StrokeCap.Round)
    }
  }
}

@Composable
internal fun ListeningCover(
  book: BookOverviewItemViewState,
  modifier: Modifier = Modifier,
  shape: Shape = MaterialTheme.shapes.small,
) {
  val cover = book.cover?.file
  var failed by remember(cover) { mutableStateOf(false) }
  Box(modifier.clip(shape)) {
    if (cover == null || failed) {
      PosterPlaceholder(book.name, Modifier.fillMaxSize(), book.author)
    } else {
      AsyncImage(
        model = cover,
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        onError = { failed = true },
      )
    }
  }
}
