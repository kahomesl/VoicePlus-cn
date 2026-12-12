package voice.core.ui

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import voice.core.data.BookId

const val POSTER_ASPECT_RATIO = 4f / 5f

@Composable
fun BookshelfCover(
  bookId: BookId,
  cover: ImmutableFile?,
  modifier: Modifier = Modifier,
  sharedTransitionScope: SharedTransitionScope? = null,
  onCoverReady: () -> Unit = {},
  compact: Boolean = false,
  name: String? = null,
  author: String? = null,
) {
  val placeholder = painterResource(R.drawable.album_art)
  var failed by remember(cover) { mutableStateOf(false) }
  Box(
    modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT_RATIO).sharedBookCover(bookId, sharedTransitionScope)
      .clip(RoundedCornerShape(if (compact) 9.dp else 15.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerHigh),
  ) {
    if (name != null && (cover == null || failed)) {
      GeneratedCover(name, Modifier.fillMaxSize(), author)
      if (cover == null) {
        val currentOnCoverReady by rememberUpdatedState(onCoverReady)
        LaunchedEffect(bookId) { currentOnCoverReady() }
      }
    } else {
      AsyncImage(
        model = cover?.file,
        contentDescription = null,
        alignment = Alignment.TopCenter,
        contentScale = ContentScale.Crop,
        placeholder = placeholder,
        error = placeholder,
        onSuccess = { onCoverReady() },
        onError = {
          failed = true
          onCoverReady()
        },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}
