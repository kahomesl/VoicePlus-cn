package voice.features.bookOverview.librivox

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import voice.core.data.OfflineMode
import voice.core.ui.GeneratedCover
import voice.core.ui.formatShortTime
import voice.core.ui.formatTime
import voice.core.ui.generatedCoverColor
import voice.core.ui.libraryAccent
import voice.core.ui.libraryAction
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
import voice.core.strings.R as StringsR

@Composable
internal fun LvDetails(
  book: LvBook,
  job: LvJob?,
  onAction: (LvBook) -> Unit,
  onClose: () -> Unit,
) {
  val app = LocalContext.current.applicationContext
  var resolved by remember(book.id) { mutableStateOf(job?.book?.takeIf { it.chapters.isNotEmpty() } ?: book) }
  var loading by remember(book.id) { mutableStateOf(false) }
  var failed by remember(book.id) { mutableStateOf(false) }
  var attempt by remember(book.id) { mutableIntStateOf(0) }
  val offline by OfflineMode.enabled.collectAsState()
  LaunchedEffect(book.id, attempt, offline) {
    if (resolved.chapters.isNotEmpty() && resolved.chapters.all { it.url.isNotBlank() }) return@LaunchedEffect
    if (offline) {
      failed = true
      return@LaunchedEffect
    }
    loading = true
    failed = false
    try {
      val loaded = loadLvDetails(book)
      resolved = loaded
      LvCatalog.rememberDetails(app, loaded)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      failed = true
    } finally {
      loading = false
    }
  }
  Dialog(
    onDismissRequest = onClose,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    val colors = MaterialTheme.colorScheme
    val tint = generatedCoverColor(book.title)
    val wash = Brush.verticalGradient(
      0f to tint.copy(alpha = if (colors.surface.luminance() < .4f) .4f else .16f),
      .65f to Color.Transparent,
    )
    Column(Modifier.fillMaxSize().libraryMist().background(wash).safeDrawingPadding()) {
      DetailsBar(book.slug, onClose)
      val chapters = resolved.chapters
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
      ) {
        item {
          BookSummary(resolved, job) { onAction(resolved) }
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              stringResource(StringsR.string.lv_browse_index),
              modifier = Modifier.weight(1f),
              fontWeight = FontWeight.Bold,
              style = MaterialTheme.typography.titleLarge,
            )
            Text(formatTime(resolved.seconds * 1000L), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
          }
          if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = libraryAccent())
          if (failed) {
            val message = when {
              offline -> StringsR.string.offline_mode_blocked
              chapters.isEmpty() -> StringsR.string.lv_browse_offline
              else -> StringsR.string.lv_browse_cached
            }
            Row(
              modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                stringResource(message),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
              )
              if (!offline) {
                Text(
                  stringResource(StringsR.string.lv_browse_retry),
                  modifier = Modifier.libraryGlass(CircleShape).clickable { attempt++ }.padding(horizontal = 19.dp, vertical = 13.dp),
                  color = libraryAccent(),
                )
              }
            }
          }
        }
        itemsIndexed(chapters) { index, chapter ->
          ChapterRow(chapter, index, index == chapters.lastIndex)
        }
      }
    }
  }
}

@Composable
private fun DetailsBar(
  slug: String,
  onClose: () -> Unit,
) {
  val context = LocalContext.current
  val opener = LocalUriHandler.current
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    IconButton(onClick = onClose, modifier = Modifier.libraryGlass(CircleShape)) {
      Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(StringsR.string.close))
    }
    Text(
      stringResource(StringsR.string.lv_browse_details),
      modifier = Modifier.weight(1f),
      textAlign = TextAlign.Center,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
    )
    IconButton(
      modifier = Modifier.libraryGlass(CircleShape),
      onClick = {
        val source = "https://librivox.org/".toUri().buildUpon().appendPath(Uri.decode(slug.trim('/'))).appendPath("").build()
        try {
          opener.openUri(source.toString())
        } catch (_: IllegalArgumentException) {
          Toast.makeText(context, StringsR.string.lv_browse_cannot_open, Toast.LENGTH_SHORT).show()
        }
      },
    ) {
      Icon(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(StringsR.string.lv_browse_open))
    }
  }
}

@Composable
private fun BookSummary(
  book: LvBook,
  job: LvJob?,
  onAction: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val count = book.chapters.size.takeIf { it > 0 } ?: book.count
  val byline = listOf(book.author, book.readerLabel()).filter { it.isNotBlank() }.joinToString(" · ")
  val facts = listOf(
    lvLanguage(book.language),
    formatShortTime(book.seconds * 1000L),
    pluralStringResource(StringsR.plurals.lv_browse_chapters, count, count),
  ).joinToString(" · ")
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    GeneratedCover(
      name = book.title,
      author = book.author,
      modifier = Modifier.width(166.dp).aspectRatio(.8f).shadow(13.dp, RoundedCornerShape(18.dp)),
    )
    Text(
      book.title,
      modifier = Modifier.padding(top = 11.dp),
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
    )
    if (byline.isNotEmpty()) Text(byline, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    Text(facts, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 11.dp)
        .libraryAction(CircleShape).clickable(role = Role.Button, onClick = onAction)
        .heightIn(min = 52.dp).padding(horizontal = 18.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
    ) {
      Icon(lvActionIcon(job), null, Modifier.size(22.dp), tint = Color.White)
      Text(lvActionLabel(job), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
    if (job?.state == LvState.ERROR && job.error != 0) {
      Text(stringResource(job.error), color = colors.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
  }
}

@Composable
private fun ChapterRow(
  chapter: LvChapter,
  index: Int,
  last: Boolean,
) {
  val colors = MaterialTheme.colorScheme
  val fill = if (colors.surface.luminance() < .4f) Color(0xC1252730) else Color(0xCEFFFFFF)
  val top = if (index == 0) 21.dp else 0.dp
  val bottom = if (last) 21.dp else 0.dp
  Column(
    Modifier.fillMaxWidth().background(fill, RoundedCornerShape(top, top, bottom, bottom)).padding(horizontal = 16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().heightIn(min = 53.dp).padding(vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text((index + 1).toString().padStart(2, '0'), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
      Column(Modifier.weight(1f)) {
        Text(chapter.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        if (chapter.reader.isNotBlank()) {
          Text(chapter.reader, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
      }
      if (chapter.seconds > 0) {
        Text(formatTime(chapter.seconds * 1000L), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
      }
    }
    if (!last) HorizontalDivider(color = colors.onSurface.copy(alpha = .075f))
  }
}
