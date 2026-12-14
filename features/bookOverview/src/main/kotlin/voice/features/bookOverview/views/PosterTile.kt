package voice.features.bookOverview.views

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.get
import coil.compose.AsyncImage
import coil.request.ImageRequest
import voice.core.ui.GeneratedCover
import voice.core.ui.POSTER_ASPECT_RATIO
import voice.core.ui.generatedCoverColor
import voice.features.bookOverview.overview.BookOverviewItemViewState

/** Square and portrait shelves share the same glass edge and artwork-tinted caption. */
@Composable
internal fun PosterTile(
  lead: BookOverviewItemViewState,
  portrait: Boolean,
  compact: Boolean,
  artwork: @Composable BoxScope.((Color) -> Unit) -> Unit,
  progress: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  detailsModifier: Modifier = Modifier,
  stacked: Boolean = false,
  details: @Composable ColumnScope.() -> Unit,
) {
  var tint by remember(lead.cover, lead.name) { mutableStateOf(generatedCoverColor(lead.name)) }
  // Keep the single and series captions on one baseline. A stack floats directly on the library.
  val overlap = if (compact) 12.dp else 26.dp
  val inset = if (compact) 9.dp else 12.dp
  val edge = lerp(tint, Color(0xFF0A101D), if (tint.luminance() > .25f) .69f else .44f)
  val finish = if (stacked) {
    Modifier
  } else {
    val shape = RoundedCornerShape(if (compact) 13.dp else 17.dp)
    Modifier.shadow(
      elevation = 7.dp,
      shape = shape,
      ambientColor = edge.copy(alpha = .38f),
      spotColor = tint.copy(alpha = .45f),
    ).border(.6.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .37f), Color.Transparent)), shape)
  }
  Box(modifier.fillMaxWidth().then(finish)) {
    if (!stacked) Box(detailsModifier.matchParentSize().background(edge))
    Column(verticalArrangement = Arrangement.spacedBy(-overlap)) {
      Box(Modifier.fillMaxWidth().aspectRatio(if (portrait) POSTER_ASPECT_RATIO else 1f)) {
        artwork { tint = it }
        if (!stacked) {
          Box(
            detailsModifier.matchParentSize().drawWithCache {
              val depth = overlap.toPx() * 2.4f
              val fade = Brush.verticalGradient(
                0f to edge.copy(alpha = 0f),
                .32f to edge.copy(alpha = .20f),
                .70f to edge.copy(alpha = .85f),
                1f to edge,
                startY = size.height - depth,
                endY = size.height,
              )
              onDrawBehind { drawRect(fade) }
            },
          )
        }
      }
      Column(
        detailsModifier.fillMaxWidth().padding(
          horizontal = inset,
          vertical = 8.dp,
        ),
        content = details,
      )
    }
    Box(
      Modifier.align(Alignment.BottomStart).fillMaxWidth()
        .padding(horizontal = inset).padding(bottom = 4.dp).height(GridBarHeight),
    ) {
      progress()
    }
  }
}

@Composable
internal fun PosterImage(
  book: BookOverviewItemViewState,
  portrait: Boolean,
  modifier: Modifier = Modifier,
  onTint: ((Color) -> Unit)? = null,
  onCoverReady: () -> Unit = {},
) {
  val cover = book.cover
  if (cover == null) {
    PosterPlaceholder(book.name, modifier, book.author)
    val currentOnCoverReady by rememberUpdatedState(onCoverReady)
    LaunchedEffect(book.id) { currentOnCoverReady() }
    return
  }
  val context = LocalContext.current
  val sample = onTint != null
  val request = remember(context, cover, sample) {
    ImageRequest.Builder(context).data(cover.file).allowHardware(!sample).build()
  }
  var failed by remember(request) { mutableStateOf(false) }
  Box(modifier) {
    if (failed) PosterPlaceholder(book.name, Modifier.fillMaxSize(), book.author)
    AsyncImage(
      model = request,
      contentDescription = null,
      modifier = Modifier.fillMaxSize(),
      alignment = if (portrait) Alignment.TopCenter else Alignment.Center,
      contentScale = ContentScale.Crop,
      onSuccess = {
        val bitmap = (it.result.drawable as? BitmapDrawable)?.bitmap
        if (onTint != null && bitmap != null) onTint(bitmap.footerColor())
        onCoverReady()
      },
      onError = {
        failed = true
        onCoverReady()
      },
    )
  }
}

// Sample just the lower artwork, using the already decoded thumbnail. No extra image requests or palettes.
private fun Bitmap.footerColor(): Color {
  var red = 0f
  var green = 0f
  var blue = 0f
  for (y in 6..8) {
    for (x in 1..4) {
      val color = Color(this[width * x / 5, height * y / 10])
      red += color.red
      green += color.green
      blue += color.blue
    }
  }
  return Color(red / 12, green / 12, blue / 12)
}

@Composable
internal fun PosterPlaceholder(
  name: String,
  modifier: Modifier = Modifier,
  author: String? = null,
) {
  GeneratedCover(name, modifier, author)
}
