package voice.features.bookOverview.librivox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import voice.core.ui.GeneratedCover
import voice.core.ui.GlassSheet
import voice.core.ui.formatShortTime
import voice.core.ui.libraryAccent
import voice.core.ui.libraryAction
import voice.core.ui.libraryGlass
import java.util.Locale
import voice.core.strings.R as StringsR

private val categories = mapOf(
  "" to StringsR.string.lv_browse_all,
  "fiction" to StringsR.string.lv_browse_fiction,
  "mystery" to StringsR.string.lv_browse_mystery,
  "adventure" to StringsR.string.lv_browse_adventure,
  "children" to StringsR.string.lv_browse_children,
  "essays" to StringsR.string.lv_essays,
  "poetry" to StringsR.string.lv_browse_poetry,
  "history" to StringsR.string.lv_browse_history,
  "philosophy" to StringsR.string.lv_browse_philosophy,
  "science" to StringsR.string.lv_browse_science,
  "biography" to StringsR.string.lv_browse_biography,
  "drama" to StringsR.string.lv_browse_drama,
  "religion" to StringsR.string.lv_browse_religion,
  "other" to StringsR.string.lv_browse_other,
)

private val languageCodes by lazy {
  Locale.getISOLanguages().map(Locale::forLanguageTag).associateBy { it.getDisplayLanguage(Locale.ENGLISH) }
}

@Composable
internal fun lvLanguage(language: String): String = when (language) {
  "" -> stringResource(StringsR.string.lv_browse_all_languages)
  "Cantonese Chinese" -> stringResource(StringsR.string.lv_browse_cantonese)
  "Multilingual" -> stringResource(StringsR.string.lv_browse_multilingual)
  else -> languageCodes[language]?.getDisplayLanguage(LocalConfiguration.current.locales[0]) ?: language
}

@Composable
internal fun LvBook.readerLabel(): String {
  val readers = remember(chapters) { chapters.map { it.reader }.filter { it.isNotBlank() }.distinct() }
  return when (readers.size) {
    0 -> ""
    1 -> stringResource(StringsR.string.lv_browse_read_by, readers.first())
    else -> stringResource(StringsR.string.lv_browse_various)
  }
}

internal fun lvActionIcon(job: LvJob?) = when (job?.state) {
  null -> Icons.Outlined.CloudDownload
  LvState.DOWNLOADING -> Icons.Rounded.PauseCircle
  LvState.PAUSED -> Icons.Rounded.PlayCircle
  LvState.ERROR -> Icons.Rounded.Refresh
  LvState.READY -> Icons.Rounded.AddCircle
  LvState.IMPORTED -> Icons.Rounded.CheckCircle
}

@Composable
internal fun lvActionLabel(job: LvJob?): String = when (job?.state) {
  null -> stringResource(StringsR.string.lv_browse_download)
  LvState.DOWNLOADING -> stringResource(StringsR.string.lv_browse_downloading, job.percent)
  LvState.PAUSED -> stringResource(StringsR.string.lv_browse_paused, job.percent)
  LvState.ERROR -> stringResource(StringsR.string.lv_browse_failed)
  LvState.READY -> stringResource(StringsR.string.lv_browse_ready)
  LvState.IMPORTED -> stringResource(StringsR.string.lv_browse_imported)
}

@Composable
internal fun LvBrowse(
  books: List<LvBook>,
  query: String,
  jobs: Map<Int, LvJob>,
  onBook: (LvBook) -> Unit,
  onAction: (LvBook) -> Unit,
) {
  var language by rememberSaveable { mutableStateOf("") }
  var category by rememberSaveable { mutableStateOf("") }
  var choosing by rememberSaveable { mutableStateOf(false) }
  val focus = LocalFocusManager.current
  val accent = libraryAccent()
  val colors = MaterialTheme.colorScheme
  val selectedCategory = category
  val selectedLanguage = language
  Column(Modifier.fillMaxSize()) {
    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(7.dp),
      contentPadding = PaddingValues(horizontal = 15.dp),
    ) {
      items(categories.keys.toList(), key = { it }) { genre ->
        val selected = genre == category
        Box(
          Modifier.selectable(selected, role = Role.Tab) {
            focus.clearFocus()
            category = genre
          }.heightIn(min = 48.dp),
          contentAlignment = Alignment.Center,
        ) {
          val chip = if (selected) Modifier.libraryAction(CircleShape) else Modifier.libraryGlass(CircleShape)
          Text(
            stringResource(categories.getValue(genre)),
            modifier = chip.padding(horizontal = 16.dp, vertical = 8.dp),
            color = if (selected) Color.White else colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
    key(query, selectedLanguage, selectedCategory) {
      val listState = rememberLazyListState()
      val results by produceState<List<LvBook>?>(null, books) {
        value = withContext(Dispatchers.Default) { filterLv(books, query, selectedLanguage, selectedCategory) }
      }
      val found = results
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 19.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(Modifier.weight(1f)) {
          if (found != null) {
            Text(
              pluralStringResource(StringsR.plurals.lv_browse_recordings, found.size, found.size),
              style = MaterialTheme.typography.labelLarge,
              color = colors.onSurfaceVariant,
            )
          }
        }
        Row(
          Modifier.clip(CircleShape).clickable {
            focus.clearFocus()
            choosing = true
          }.heightIn(min = 48.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(lvLanguage(language), color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
          Icon(Icons.Rounded.ExpandMore, null, Modifier.size(19.dp), tint = accent)
        }
      }
      if (found == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent)
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          state = listState,
          contentPadding = PaddingValues(start = 13.dp, end = 13.dp, bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (found.isEmpty()) {
            item {
              val filtered = language.isNotEmpty() || category.isNotEmpty()
              EmptyResults(filtered) {
                category = ""
                language = ""
              }
            }
          }
          items(found, key = { it.id }) { book ->
            ResultRow(
              book = book,
              query = query.trim(),
              job = jobs[book.id],
              onOpen = {
                focus.clearFocus()
                onBook(book)
              },
              onAction = {
                focus.clearFocus()
                onAction(book)
              },
            )
          }
        }
      }
    }
  }
  if (choosing) {
    LanguageSheet(books, language, onClose = { choosing = false }) {
      language = it
      choosing = false
    }
  }
}

@Composable
private fun EmptyResults(
  filtered: Boolean,
  onReset: () -> Unit,
) {
  Column(
    Modifier.fillMaxWidth().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(Icons.Rounded.SearchOff, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(stringResource(StringsR.string.lv_browse_no_results), style = MaterialTheme.typography.titleMedium)
    if (filtered) {
      Text(
        stringResource(StringsR.string.lv_browse_reset),
        Modifier.libraryGlass(CircleShape).clickable(onClick = onReset).padding(horizontal = 20.dp, vertical = 14.dp),
        color = libraryAccent(),
      )
    } else {
      Text(stringResource(StringsR.string.lv_browse_search_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun LanguageSheet(
  books: List<LvBook>,
  language: String,
  onClose: () -> Unit,
  onChoose: (String) -> Unit,
) {
  val counts = remember(books) { books.groupingBy { it.language }.eachCount() }
  val languages = remember(counts) {
    val priority = listOf("", "Chinese", "English", "Cantonese Chinese")
    priority + (counts.keys - priority.toSet()).sortedByDescending { counts[it] }
  }
  GlassSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Row(Modifier.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
      Text(
        stringResource(StringsR.string.lv_browse_language),
        modifier = Modifier.weight(1f),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      IconButton(onClick = onClose) {
        Icon(Icons.Rounded.Close, stringResource(StringsR.string.close))
      }
    }
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
      items(languages, key = { it }) { code ->
        val selected = language == code
        val accent = libraryAccent()
        Row(
          Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(if (selected) accent.copy(alpha = .1f) else Color.Transparent)
            .selectable(selected, role = Role.RadioButton) { onChoose(code) }
            .padding(horizontal = 16.dp, vertical = 15.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(lvLanguage(code), Modifier.weight(1f), color = if (selected) accent else MaterialTheme.colorScheme.onSurface)
          Text((counts[code] ?: books.size).toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
          if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = accent)
        }
      }
    }
  }
}

private val versionPattern = Regex("""\s*\(version\s+(\d+)(?:,[^)]*)?\)\s*$""", RegexOption.IGNORE_CASE)

@Composable
private fun ResultRow(
  book: LvBook,
  query: String,
  job: LvJob?,
  onOpen: () -> Unit,
  onAction: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val accent = libraryAccent()
  val match = remember(book, query) {
    if (query.isBlank() || book.title.contains(query, ignoreCase = true)) {
      null
    } else {
      book.chapters.firstOrNull { it.title.contains(query, ignoreCase = true) }?.title
    }
  }
  val version = remember(book.title) { versionPattern.find(book.title)?.groupValues?.get(1)?.toIntOrNull() }
  val title = if (version == null) book.title else book.title.substringBeforeLast('(').trim()
  val meta = listOf(book.author, book.readerLabel()).filter { it.isNotBlank() }.joinToString(" · ")
  Row(
    modifier = Modifier.fillMaxWidth().libraryGlass(RoundedCornerShape(21.dp))
      .clickable(onClick = onOpen).padding(start = 11.dp, top = 10.dp, bottom = 10.dp, end = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.width(64.dp).aspectRatio(.8f).clip(RoundedCornerShape(10.dp))) {
      GeneratedCover(name = book.title, modifier = Modifier.matchParentSize())
      Text(
        title,
        modifier = Modifier.padding(6.dp),
        fontFamily = FontFamily.Serif,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        color = Color.White,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.width(13.dp))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
          title,
          modifier = Modifier.weight(1f, fill = false),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (version != null) {
          Text(
            stringResource(StringsR.string.lv_browse_version, version),
            Modifier.background(accent.copy(alpha = .10f), RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
          )
        }
      }
      if (meta.isNotBlank()) {
        Text(
          meta,
          color = colors.onSurfaceVariant,
          style = MaterialTheme.typography.bodySmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      val facts = lvLanguage(book.language) + " · " + formatShortTime(book.seconds * 1000L)
      Text(
        if (match == null) facts else stringResource(StringsR.string.lv_browse_match, match),
        style = MaterialTheme.typography.bodySmall,
        color = if (match == null) colors.onSurfaceVariant else accent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (job?.state == LvState.DOWNLOADING || job?.state == LvState.PAUSED) {
        LinearProgressIndicator(progress = { job.percent / 100f }, modifier = Modifier.fillMaxWidth(), color = accent)
      }
    }
    IconButton(onClick = onAction) {
      Icon(
        imageVector = lvActionIcon(job),
        contentDescription = lvActionLabel(job) + " · " + book.title,
        tint = if (job?.state == LvState.ERROR) colors.error else accent,
      )
    }
  }
}
