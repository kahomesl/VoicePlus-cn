package voice.core.ui

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import voice.core.data.BookId

const val PosterAspectRatio = 4f / 5f

@Composable
fun BookshelfCover(
  bookId: BookId,
  cover: ImmutableFile?,
  modifier: Modifier = Modifier,
  sharedTransitionScope: SharedTransitionScope? = null,
  onCoverReady: () -> Unit = {},
  compact: Boolean = false,
) {
  val placeholder = painterResource(R.drawable.album_art)
  AsyncImage(
    model = cover?.file,
    contentDescription = null,
    alignment = Alignment.TopCenter,
    contentScale = ContentScale.Crop,
    placeholder = placeholder,
    error = placeholder,
    onSuccess = { onCoverReady() },
    onError = { onCoverReady() },
    modifier = modifier
      .fillMaxWidth()
      .aspectRatio(PosterAspectRatio)
      .sharedBookCover(bookId, sharedTransitionScope)
      .clip(RoundedCornerShape(if (compact) 10.dp else 16.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerHigh),
  )
}
