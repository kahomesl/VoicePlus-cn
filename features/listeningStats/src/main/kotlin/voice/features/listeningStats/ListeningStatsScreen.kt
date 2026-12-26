package voice.features.listeningStats

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavEntry
import coil.compose.AsyncImage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.launch
import voice.core.common.rootGraphAs
import voice.core.ui.BookshelfCover
import voice.core.ui.GlassSheet
import voice.core.ui.GlassTopAppBar
import voice.core.ui.RatingStars
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
import voice.navigation.Destination
import voice.navigation.NavEntryProvider
import java.text.DecimalFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR

@ContributesTo(AppScope::class)
interface ListeningStatsGraph {
  val listeningStatsViewModel: ListeningStatsViewModel
}

@ContributesTo(AppScope::class)
interface ListeningStatsProvider {

  @Provides
  @IntoSet
  fun listeningStatsNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.ListeningStatistics> { key ->
    NavEntry(key) {
      ListeningStatsScreen()
    }
  }
}

@Composable
fun ListeningStatsScreen() {
  val viewModel = retain { rootGraphAs<ListeningStatsGraph>().listeningStatsViewModel }
  val scope = rememberCoroutineScope()
  ListeningStatsScreen(
    viewState = viewModel.viewState(),
    onClose = viewModel::onClose,
    onChangeFinishDate = { book, date -> scope.launch { viewModel.changeFinishDate(book, date) } },
    onRate = { book, rating -> scope.launch { viewModel.rate(book, rating) } },
  )
}

@Composable
internal fun ListeningStatsScreen(
  viewState: ListeningStatsViewState?,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  onChangeFinishDate: (FinishedBookStats, LocalDate) -> Unit = { _, _ -> },
  onRate: (FinishedBookStats, Int?) -> Unit = { _, _ -> },
) {
  var selectedBook by remember { mutableStateOf<FinishedBookStats?>(null) }
  Scaffold(
    modifier = modifier.libraryMist(),
    containerColor = Color.Transparent,
    topBar = {
      GlassTopAppBar(
        title = { Text(stringResource(StringsR.string.listening_stats), fontWeight = FontWeight.SemiBold) },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = stringResource(StringsR.string.close))
          }
        },
      )
    },
  ) { paddingValues ->
    // Keep the title and close button usable while the first aggregation is running.
    if (viewState == null) return@Scaffold
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(paddingValues),
      contentAlignment = Alignment.TopCenter,
    ) {
      val stacked = maxWidth.value < 312f * LocalConfiguration.current.fontScale
      val listening = viewState.totalLifetimeMs > 0L
      val books = viewState.finishedBooks
      var showAll by rememberSaveable { mutableStateOf(false) }
      val selectBook: (FinishedBookStats) -> Unit = { selectedBook = it }
      val section = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)
      LazyColumn(
        modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 14.dp),
      ) {
        item(key = "overview") {
          if (listening) {
            TimeOverview(viewState)
            RecentTotals(viewState, stacked)
          } else {
            EmptyActivity()
          }
        }
        if (listening) {
          item(key = "trend") { Box(section) { ListeningTrend(viewState, stacked) } }
          item(key = "streak") { Box(section) { Streak(viewState, stacked) } }
        }
        if (books.isNotEmpty()) {
          item(key = "finished") {
            FinishedBooks(books, viewState.bookJackets, showAll, { showAll = !showAll }, selectBook)
          }
          if (showAll) finishedYears(viewState.finishedByYear, viewState.bookJackets, selectBook)
          item(key = "finished-gap") { Spacer(Modifier.height(16.dp)) }
        }
        if (viewState.booksInLibrary > 0) {
          item(key = "progress") { Box(section) { LibraryProgress(viewState) } }
        }
        if (listening) {
          item(key = "records") { Box(section) { Records(viewState) } }
        }
      }
    }
  }
  if (viewState == null) return
  selectedBook?.let { book ->
    FinishedBookDetailsSheet(
      book = book,
      jacket = viewState.bookJackets,
      onDismiss = { selectedBook = null },
      onChangeFinishDate = { date ->
        onChangeFinishDate(book, date)
        selectedBook = null
      },
      onRate = { onRate(book, it) },
    )
  }
}

@Composable
private fun EmptyActivity() {
  Column(
    Modifier.fillMaxWidth().soundRibbon().padding(horizontal = 28.dp, vertical = 48.dp),
  ) {
    Icon(Icons.Rounded.Headphones, null, Modifier.size(40.dp), tint = libraryAccent())
    Text(
      stringResource(StringsR.string.listening_stats_no_data),
      style = MaterialTheme.typography.titleMedium,
      modifier = Modifier.fillMaxWidth(.72f).padding(top = 18.dp),
    )
  }
}

@Composable
private fun TimeOverview(state: ListeningStatsViewState) {
  val accent = libraryAccent()
  val colors = MaterialTheme.colorScheme
  Column(Modifier.fillMaxWidth().soundRibbon().padding(start = 24.dp, end = 18.dp, top = 9.dp, bottom = 21.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Icon(Icons.Rounded.Headphones, null, Modifier.size(19.dp), tint = accent)
      Text(
        stringResource(StringsR.string.listening_stats_total_lifetime),
        style = MaterialTheme.typography.titleSmall,
        color = colors.onSurfaceVariant,
      )
    }
    val duration = formatDuration(state.totalLifetimeMs)
    val headline = buildAnnotatedString {
      append(duration)
      // Size units separately while keeping the localized order, spacing and spoken duration.
      duration.forEachIndexed { index, char ->
        if (!char.isDigit()) {
          addStyle(SpanStyle(fontSize = if (char.isWhitespace()) .58.em else .35.em, fontWeight = FontWeight.Medium), index, index + 1)
        }
      }
    }
    Text(
      text = headline,
      maxLines = 1,
      autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = 50.sp),
      style = MaterialTheme.typography.displayMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-.5).sp,
        fontFeatureSettings = "tnum",
      ),
      modifier = Modifier.fillMaxWidth(.68f),
    )
    state.firstListeningDateLabel?.let {
      Text(
        stringResource(StringsR.string.listening_stats_since, it),
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun RecentTotals(
  state: ListeningStatsViewState,
  stacked: Boolean,
) {
  val delta = state.weekChangePercent
  val comparison = when {
    delta == null || delta == 0 -> null
    delta > 0 -> stringResource(StringsR.string.listening_stats_week_delta_more, delta)
    else -> stringResource(StringsR.string.listening_stats_week_delta_less, -delta)
  }
  if (stacked) {
    Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
      StatRow(stringResource(StringsR.string.listening_stats_today), formatDuration(state.todayMs))
      StatRow(stringResource(StringsR.string.listening_stats_this_week), formatDuration(state.thisWeekMs), comparison)
      StatRow(stringResource(StringsR.string.listening_stats_this_month), formatDuration(state.thisMonthMs))
    }
    return
  }
  Row(
    Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp, bottom = 17.dp),
    horizontalArrangement = Arrangement.spacedBy(9.dp),
  ) {
    Metric(StringsR.string.listening_stats_today, state.todayMs, Modifier.weight(1f))
    SummaryDivider()
    Metric(StringsR.string.listening_stats_this_week, state.thisWeekMs, Modifier.weight(1f), comparison)
    SummaryDivider()
    Metric(StringsR.string.listening_stats_this_month, state.thisMonthMs, Modifier.weight(1f))
  }
}

@Composable
private fun SummaryDivider() {
  Box(
    Modifier.padding(top = 7.dp, end = 4.dp).width(.7.dp).height(32.dp)
      .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .12f)),
  )
}

@Composable
private fun Metric(
  label: Int,
  millis: Long,
  modifier: Modifier = Modifier,
  comparison: String? = null,
) {
  Column(modifier.semantics(mergeDescendants = true) {}) {
    Text(
      stringResource(label),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      style = MaterialTheme.typography.bodySmall,
    )
    Text(
      formatDuration(millis),
      modifier = Modifier.padding(top = 3.dp),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      autoSize = TextAutoSize.StepBased(11.sp, 18.sp),
    )
    comparison?.let {
      Text(
        it,
        style = MaterialTheme.typography.labelSmall,
        color = libraryAccent(),
        modifier = Modifier.padding(top = 1.dp),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(9.sp, 11.sp),
      )
    }
  }
}

@Composable
private fun Streak(
  state: ListeningStatsViewState,
  stacked: Boolean,
) {
  val colors = MaterialTheme.colorScheme
  val accent = libraryAccent()
  val locale = LocalConfiguration.current.locales[0]
  val fire = Color(0xFFEF742B)
  val days = state.dailyData.takeLast(7)
  val longest = pluralStringResource(StringsR.plurals.listening_stats_streak_days, state.longestStreak, state.longestStreak)
  FlowRow(
    Modifier.fillMaxWidth().libraryGlass(RoundedCornerShape(23.dp)).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(if (stacked) Modifier.fillMaxWidth() else Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(21.dp), tint = if (state.currentStreak > 0) fire else colors.outline)
        Text(
          stringResource(StringsR.string.stats_run, state.currentStreak),
          maxLines = 1,
          autoSize = TextAutoSize.StepBased(11.sp, 16.sp),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
      Text(
        stringResource(StringsR.string.stats_best_run, longest),
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(top = 5.dp, start = 3.dp),
      )
    }
    Row(Modifier.fillMaxWidth(if (stacked) 1f else .54f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      val format = monthDayFormatter()
      days.forEachIndexed { index, point ->
        val date = state.asOf.minusDays((days.lastIndex - index).toLong())
        val text = stringResource(StringsR.string.listening_stats_selected_period, date.format(format), formatDuration(point.valueMs))
        val heard = point.valueMs > 0L
        Column(
          modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = text },
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            date.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, locale),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
          )
          Box(
            Modifier
              .widthIn(max = 23.dp)
              .fillMaxWidth()
              .aspectRatio(1f)
              .background(if (heard) accent else colors.onSurface.copy(alpha = .08f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            if (heard) {
              Icon(
                Icons.Rounded.Check,
                null,
                modifier = Modifier.fillMaxSize(.72f),
                tint = if (accent.luminance() > .42f) Color(0xFF0D233A) else Color.White,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun Records(viewState: ListeningStatsViewState) {
  Column {
    SectionTitle(stringResource(StringsR.string.stats_personal))
    StatsCard {
      StatRow(
        stringResource(StringsR.string.listening_stats_longest_day),
        formatDuration(viewState.longestDayMs),
        viewState.longestDayLabel,
      )
      RowDivider()
      StatRow(
        stringResource(StringsR.string.listening_stats_biggest_month),
        formatDuration(viewState.biggestMonthMs),
        viewState.biggestMonthLabel,
      )
      RowDivider()
      StatRow(stringResource(StringsR.string.listening_stats_best_day_of_week), viewState.bestDayOfWeek ?: "—")
      RowDivider()
      StatRow(stringResource(StringsR.string.listening_stats_avg_session), formatDuration(viewState.avgSessionMs))
    }
  }
}

@Composable
private fun FinishedBooks(
  books: List<FinishedBookStats>,
  jacket: Boolean,
  showAll: Boolean,
  onToggle: () -> Unit,
  onBookClick: (FinishedBookStats) -> Unit,
) {
  Column(Modifier.padding(horizontal = 16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      SectionTitle(stringResource(StringsR.string.listening_stats_finished), Modifier.weight(1f))
      TextButton(onClick = onToggle) {
        Text(
          if (showAll) {
            stringResource(
              StringsR.string.listening_stats_show_fewer,
            )
          } else {
            stringResource(StringsR.string.stats_all, books.size)
          },
          color = libraryAccent(),
        )
        Icon(if (showAll) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.size(18.dp), tint = libraryAccent())
      }
    }
    if (!showAll) {
      LazyRow(
        contentPadding = PaddingValues(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        items(books.take(RECENT_FINISHED_BOOKS), key = { it.bookId.value }) { book ->
          Column(
            modifier = Modifier
              .width(98.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable(role = Role.Button) { onBookClick(book) },
          ) {
            Box(Modifier.shadow(4.dp, RoundedCornerShape(12.dp))) {
              StatsCover(book, jacket, width = 98.dp)
            }
            Text(
              book.name,
              style = MaterialTheme.typography.titleSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(top = 7.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
              book.finishedDate?.let { date ->
                Text(
                  date.format(monthDayFormatter()),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  style = MaterialTheme.typography.bodySmall,
                  maxLines = 1,
                  modifier = Modifier.weight(1f, fill = false),
                  overflow = TextOverflow.Ellipsis,
                )
              }
              book.rating?.let { stars ->
                val description = pluralStringResource(StringsR.plurals.rating_label, stars, stars)
                Icon(Icons.Rounded.Star, null, Modifier.size(13.dp), tint = Color(0xFFF0A22E))
                Text(
                  stars.toString(),
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier.clearAndSetSemantics { contentDescription = description },
                )
              }
            }
          }
        }
      }
    }
  }
}

private fun LazyListScope.finishedYears(
  years: Map<Int?, List<FinishedBookStats>>,
  jacket: Boolean,
  onBookClick: (FinishedBookStats) -> Unit,
) {
  years.forEach { (year, group) ->
    item(key = "year:$year", contentType = "year") {
      val label = if (year == null) {
        stringResource(StringsR.string.listening_stats_undated)
      } else {
        pluralStringResource(StringsR.plurals.listening_stats_year_books, group.size, year.toString(), group.size)
      }
      Text(label, style = MaterialTheme.typography.labelLarge, color = libraryAccent(), modifier = Modifier.padding(16.dp, 8.dp))
    }
    itemsIndexed(group, key = { _, book -> "book:${book.bookId.value}" }, contentType = { _, _ -> "book" }) { index, book ->
      // Crop a uniform round rect at internal joins. This keeps one continuous glass surface
      // without drawing a shadow and a separate path border through every row.
      val above = if (index == 0) 0.dp else 20.dp
      val below = if (index == group.lastIndex) 0.dp else 20.dp
      Box(
        Modifier
          .clipToBounds()
          .padding(horizontal = 16.dp)
          .layout { measurable, constraints ->
            val row = measurable.measure(constraints)
            layout(row.width, row.height - above.roundToPx() - below.roundToPx()) {
              row.placeRelative(0, -above.roundToPx())
            }
          }
          .libraryGlass(RoundedCornerShape(20.dp))
          .padding(top = maxOf(above, 6.dp), bottom = maxOf(below, 6.dp)),
      ) {
        FinishedBookRow(book, jacket) { onBookClick(book) }
      }
    }
  }
}

@Composable
private fun FinishedBookRow(
  book: FinishedBookStats,
  jacket: Boolean,
  onClick: () -> Unit,
) {
  val days = book.daysToFinish()
  val detailParts = listOfNotNull(
    formatDuration(book.listenedMs).takeIf { book.listenedMs > 0 },
    days?.let { pluralStringResource(StringsR.plurals.listening_stats_streak_days, it, it) },
  )
  val details = detailParts.joinToString(" · ")
  val finishedOn = book.finishedDate?.let { stringResource(StringsR.string.book_finished_on, it.format(monthDayFormatter())) }
  val rating = book.rating?.let { pluralStringResource(StringsR.plurals.rating_label, it, it) }
  // Screen readers hear the title first, then this: when, how long, and the rating.
  val spoken = (listOfNotNull(finishedOn) + detailParts + listOfNotNull(rating)).joinToString(", ")
  val locale = LocalConfiguration.current.locales[0]
  val month = remember(book.finishedDate, locale) {
    book.finishedDate?.month?.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, locale)?.uppercase(locale)
  }
  // One line each and a fixed height, rated or not, so the list reads as an even timeline.
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(role = Role.Button, onClick = onClick)
      .padding(start = 12.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // The finish date as a small calendar mark: the day, and the month under it. Each shrinks rather
    // than wraps, so long month names and large text keep the row one height.
    Column(
      modifier = Modifier.width(34.dp).clearAndSetSemantics {},
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (book.finishedDate != null && month != null) {
        val day = MaterialTheme.typography.titleMedium
        val monthStyle = MaterialTheme.typography.labelSmall
        Text(
          book.finishedDate.dayOfMonth.toString(),
          style = day,
          maxLines = 1,
          autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = day.fontSize),
        )
        Text(
          month,
          style = monthStyle,
          color = libraryAccent(),
          maxLines = 1,
          autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = monthStyle.fontSize),
        )
      }
    }
    // Sized by the cover alone: the rating tag overhangs it without widening the row.
    Box {
      StatsCover(book, jacket, width = if (jacket) 30.dp else 44.dp, compact = true)
      // The rating rides on the cover's corner, in the finished medal's colours, so no line ever wraps for it.
      book.rating?.let {
        Text(
          text = "★$it",
          modifier = Modifier
            .matchParentSize()
            .wrapContentSize(Alignment.BottomEnd, unbounded = true)
            .offset(x = 6.dp, y = 5.dp)
            .clearAndSetSemantics {}
            // A ring in the card's colour around the tag, outside it so it never covers the text.
            .background(MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
            .padding(2.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
            .padding(horizontal = 5.dp, vertical = 1.dp),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
    }
    Column(Modifier.weight(1f).padding(start = 4.dp)) {
      Text(
        text = book.name,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = details,
        modifier = Modifier.semantics { contentDescription = spoken },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * A finished book's cover in the library's look, like the player's: a 2:3 book jacket in Books, and
 * otherwise a square like the Grid and List covers, which suits audiobook art.
 */
@Composable
private fun StatsCover(
  book: FinishedBookStats,
  jacket: Boolean,
  width: Dp,
  compact: Boolean = false,
) {
  if (jacket) {
    BookshelfCover(book.bookId, book.cover, Modifier.width(width).testTag("finished-cover:jacket"), compact = compact)
  } else {
    AsyncImage(
      modifier = Modifier
        .testTag("finished-cover:square")
        .size(width)
        .clip(if (compact) MaterialTheme.shapes.extraSmall else MaterialTheme.shapes.medium),
      model = book.cover?.file,
      placeholder = painterResource(id = UiR.drawable.album_art),
      error = painterResource(id = UiR.drawable.album_art),
      contentScale = ContentScale.Crop,
      contentDescription = null,
    )
  }
}

@Composable
private fun FinishedBookDetailsSheet(
  book: FinishedBookStats,
  jacket: Boolean,
  onDismiss: () -> Unit,
  onChangeFinishDate: (LocalDate) -> Unit,
  onRate: (Int?) -> Unit,
) {
  var pickingDate by remember { mutableStateOf(false) }
  // The sheet holds a snapshot of the book; show a new rating straight away.
  var rating by remember(book) { mutableStateOf(book.rating) }
  val speedFormat = remember { DecimalFormat("0.##") }
  if (pickingDate) {
    FinishDatePicker(
      initial = book.finishedDate ?: LocalDate.now(),
      after = book.finishDateFloor,
      onPick = {
        pickingDate = false
        onChangeFinishDate(it)
      },
      onDismiss = { pickingDate = false },
    )
  }
  GlassSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Box(
      modifier = Modifier.fillMaxWidth(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 600.dp)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp)
          .padding(bottom = 32.dp),
      ) {
        ListItem(
          // The sheet's own colour, not a lighter box behind the title.
          colors = ListItemDefaults.colors(containerColor = Color.Transparent),
          headlineContent = {
            Text(
              text = book.name,
              style = MaterialTheme.typography.titleLarge,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          },
          supportingContent = book.finishedDateLabel?.let { date ->
            {
              Text(
                text = stringResource(StringsR.string.book_finished_on, date),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          },
          leadingContent = { StatsCover(book, jacket, width = if (jacket) 56.dp else 72.dp) },
        )
        RatingStars(
          rating = rating,
          onRate = {
            rating = it
            onRate(it)
          },
          modifier = Modifier.padding(start = 4.dp),
        )
        if (book.sessionCount > 0 || book.durationMs > 0) {
          val metrics = buildList {
            if (book.sessionCount > 0) add(StringsR.string.listening_stats_listening to formatDuration(book.listenedMs))
            if (book.durationMs > 0) add(StringsR.string.listening_stats_book_length to formatDuration(book.durationMs))
            if (book.sessionCount > 0) {
              book.daysToFinish()?.let { days ->
                add(
                  StringsR.string.listening_stats_start_to_finish to
                    pluralStringResource(StringsR.plurals.listening_stats_streak_days, days, days),
                )
              }
              add(StringsR.string.listening_stats_sessions to book.sessionCount.toString())
            }
          }
          StatsCard {
            metrics.chunked(2).forEachIndexed { i, pair ->
              if (i > 0) RowDivider()
              Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (label, value) ->
                  Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                    Text(
                      stringResource(label),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                      value,
                      style = MaterialTheme.typography.titleLarge,
                      fontWeight = FontWeight.Bold,
                      color = libraryAccent(),
                      maxLines = 1,
                      autoSize = TextAutoSize.StepBased(12.sp, 20.sp),
                    )
                  }
                }
              }
            }
          }
        }
        if (book.dailyMs.size > 1) {
          SectionTitle(
            stringResource(StringsR.string.listening_stats_day_by_day),
            Modifier.padding(top = 20.dp, bottom = 8.dp),
          )
          DayBars(book)
        }
        if (book.sessionCount > 0 || book.completionCount != null) {
          StatsCard {
            val rows = buildList {
              if (book.sessionCount > 0) {
                add(stringResource(StringsR.string.listening_stats_longest_session) to formatDuration(book.longestSessionMs))
                add(stringResource(StringsR.string.listening_stats_avg_session) to formatDuration(book.listenedMs / book.sessionCount))
                add(stringResource(StringsR.string.playback_speed) to "${speedFormat.format(book.playbackSpeed)}×")
              }
              book.firstListenedDateLabel?.let { add(stringResource(StringsR.string.listening_stats_first_listened) to it) }
              // An unknown count (a finish from before tracking) is left out rather than guessed.
              book.completionCount?.let { count ->
                add(
                  stringResource(StringsR.string.listening_stats_completed) to
                    pluralStringResource(StringsR.plurals.listening_stats_completion_count, count, count),
                )
              }
            }
            rows.forEachIndexed { index, (label, value) ->
              if (index > 0) RowDivider()
              StatRow(label, value)
            }
          }
        }
        if (book.canChangeFinishDate) {
          TextButton(
            onClick = { pickingDate = true },
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 12.dp),
          ) {
            Text(stringResource(StringsR.string.listening_stats_change_finish_date))
          }
        }
      }
    }
  }
}

@Composable
private fun DayBars(book: FinishedBookStats) {
  val max = book.dailyMs.max().coerceAtLeast(1L)
  val primary = libraryAccent()
  val idle = MaterialTheme.colorScheme.outlineVariant
  Column {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(96.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.Bottom,
    ) {
      book.dailyMs.forEach { ms ->
        Box(Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
          Box(
            Modifier
              .widthIn(max = 26.dp)
              .fillMaxWidth()
              .fillMaxHeight((ms.toFloat() / max).coerceAtLeast(0.05f))
              .clip(RoundedCornerShape(6.dp))
              .background(if (ms > 0) primary else idle),
          )
        }
      }
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val formatter = monthDayFormatter()
      listOfNotNull(book.readStartDate, book.finishedDate).forEach {
        Text(it.format(formatter), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinishDatePicker(
  initial: LocalDate,
  after: LocalDate?,
  onPick: (LocalDate) -> Unit,
  onDismiss: () -> Unit,
) {
  // DatePicker counts in UTC midnights, so convert at UTC to keep the calendar day intact.
  val state = rememberDatePickerState(
    initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    selectableDates = object : SelectableDates {
      override fun isSelectableDate(utcTimeMillis: Long): Boolean {
        val date = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return date <= LocalDate.now() && (after == null || date > after)
      }
    },
  )
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        onClick = {
          state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
        },
      ) { Text(stringResource(StringsR.string.listening_stats_set_date)) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(StringsR.string.dialog_cancel)) }
    },
  ) {
    DatePicker(state)
  }
}

/** Days from the first listen to the finish, counting both; null when either end is unknown. */
private fun FinishedBookStats.daysToFinish(): Int? {
  val start = readStartDate ?: return null
  val end = finishedDate ?: return null
  return (end.toEpochDay() - start.toEpochDay() + 1).toInt().takeIf { it > 0 }
}

/** "Nov 8" in the reader's locale: the year is already given by the group heading. */
@Composable
private fun monthDayFormatter(): DateTimeFormatter {
  val locale = LocalConfiguration.current.locales[0]
  return remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale) }
}

@Composable
private fun LibraryProgress(viewState: ListeningStatsViewState) {
  val progress = (viewState.booksCompleted.toFloat() / viewState.booksInLibrary).coerceIn(0f, 1f)
  Column(Modifier.fillMaxWidth().libraryGlass(RoundedCornerShape(21.dp)).padding(16.dp)) {
    StatRow(
      stringResource(StringsR.string.listening_stats_library_completed),
      pluralStringResource(
        StringsR.plurals.listening_stats_library_progress,
        viewState.booksInLibrary,
        viewState.booksCompleted,
        viewState.booksInLibrary,
      ),
    )
    LinearProgressIndicator(
      progress = { progress },
      modifier = Modifier.fillMaxWidth().padding(top = 13.dp).height(7.dp).clip(CircleShape),
      color = libraryAccent(),
      trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      gapSize = 0.dp,
      drawStopIndicator = {},
    )
  }
}

@Composable
private fun StatsCard(content: @Composable () -> Unit) {
  Column(Modifier.padding(top = 10.dp).fillMaxWidth().libraryGlass(RoundedCornerShape(22.dp)).padding(17.dp)) {
    content()
  }
}

@Composable
private fun RowDivider() {
  HorizontalDivider(
    modifier = Modifier.padding(vertical = 8.dp),
    color = MaterialTheme.colorScheme.outlineVariant,
  )
}

@Composable
private fun StatRow(
  label: String,
  value: String,
  supporting: String? = null,
  badge: String? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )
    Column(
      modifier = Modifier.padding(start = 12.dp),
      horizontalAlignment = Alignment.End,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = value,
          style = MaterialTheme.typography.labelLarge,
          textAlign = TextAlign.End,
        )
        badge?.let {
          Text(
            text = it,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.padding(start = 6.dp),
          )
        }
      }
      supporting?.let {
        Text(
          text = it,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(top = 2.dp),
        )
      }
    }
  }
}

@Composable
private fun SectionTitle(
  title: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text = title,
    style = MaterialTheme.typography.titleLarge,
    fontWeight = FontWeight.Bold,
    modifier = modifier,
  )
}

@Composable
internal fun formatDuration(ms: Long): String {
  val hours = ms / 3_600_000
  val minutes = (ms % 3_600_000) / 60_000
  val seconds = (ms % 60_000) / 1_000
  return when {
    hours > 0 -> stringResource(StringsR.string.duration_hours_minutes, hours, minutes)
    minutes > 0 && seconds == 0L -> stringResource(StringsR.string.duration_minutes, minutes)
    minutes > 0 -> stringResource(StringsR.string.duration_minutes_seconds, minutes, seconds)
    seconds > 0 -> stringResource(StringsR.string.duration_seconds, seconds)
    else -> stringResource(StringsR.string.duration_minutes, 0)
  }
}

private const val RECENT_FINISHED_BOOKS = 5
