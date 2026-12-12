package voice.features.bookOverview.series

import androidx.activity.compose.BackHandler
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import voice.core.data.BookId
import voice.core.ui.POSTER_ASPECT_RATIO
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
import voice.features.bookOverview.overview.BookOverviewLayoutMode
import voice.features.bookOverview.views.BooksTileVerticalPadding
import voice.features.bookOverview.views.BookshelfBook
import voice.features.bookOverview.views.GridBarHeight
import voice.features.bookOverview.views.GridBookBody
import voice.features.bookOverview.views.PosterImage
import voice.features.bookOverview.views.PosterTile
import voice.features.bookOverview.views.TileSubtitleStyle
import voice.features.bookOverview.views.TileTextGap
import voice.features.bookOverview.views.booksColumnCount
import voice.features.bookOverview.views.gridTitleStyle
import kotlin.math.roundToInt
import voice.core.strings.R as StringsR

@Composable
internal fun SeriesCard(
  entry: LibraryEntry,
  onClick: (Rect) -> Unit,
  onLongClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
  listMode: Boolean = false,
  booksMode: Boolean = false,
  expanded: Boolean = false,
  compact: Boolean = false,
) {
  val focusRequester = remember { FocusRequester() }
  // The stack frame, measured only when the stack is tapped and the series flies open.
  val cover = remember { arrayOfNulls<LayoutCoordinates>(1) }
  var wasExpanded by remember { mutableStateOf(false) }
  LaunchedEffect(expanded) {
    if (wasExpanded && !expanded) focusRequester.requestFocus()
    wasExpanded = expanded
  }
  Box(
    modifier = modifier.testTag(
      entry.key,
    ).fillMaxWidth().focusRequester(focusRequester)
      .graphicsLayer { alpha = if (expanded) 0f else 1f }
      .then(if (listMode) Modifier.libraryGlass(RoundedCornerShape(23.dp)) else Modifier)
      // No ripple: the stack flies open at once, which answers the tap, and a ripple would play unseen
      // behind the opening on the render thread, costing every other frame of it.
      .combinedClickable(
        interactionSource = null,
        indication = null,
        onClick = { onClick(cover[0]?.takeIf { it.isAttached }?.let { Rect(it.positionInWindow(), it.size.toSize()) } ?: Rect.Zero) },
        onLongClick = onLongClick,
        role = Role.Button,
      ),
  ) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
      if (listMode) {
        Row(
          Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
            SeriesCovers(entry, { cover[0] = it }, portrait = true, modifier = Modifier.size(61.dp, 76.dp), compact = true)
          }
          SeriesLabel(entry, Modifier.weight(1f), listMode = true)
          Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      } else {
        PosterTile(
          lead = entry.books.first().value,
          portrait = booksMode,
          compact = compact,
          stacked = true,
          modifier = Modifier.padding(vertical = if (booksMode) BooksTileVerticalPadding else 0.dp),
          artwork = {
            SeriesCovers(
              entry,
              { cover[0] = it },
              portrait = booksMode,
              modifier = Modifier.fillMaxSize(),
              compact = compact,
            )
          },
          progress = {
            if (entry.books.any { it.value.finished || it.value.progress > 0f }) {
              SeriesProgress(entry, Modifier.height(GridBarHeight))
            }
          },
        ) {
          SeriesLabel(entry, compact = compact)
        }
      }
    }
  }
}

@Composable
private fun SeriesLabel(
  entry: LibraryEntry,
  modifier: Modifier = Modifier,
  listMode: Boolean = false,
  compact: Boolean = false,
) {
  val count = entry.books.size
  val finished = entry.books.count { it.value.finished }
  val style = gridTitleStyle(compact)
  Column(modifier.fillMaxWidth(), horizontalAlignment = if (listMode) Alignment.Start else Alignment.CenterHorizontally) {
    Text(
      entry.seriesName.orEmpty(),
      style = style,
      autoSize = if (listMode) null else TextAutoSize.StepBased(minFontSize = if (compact) 12.sp else 13.sp, maxFontSize = style.fontSize),
      color = LocalContentColor.current,
      maxLines = if (listMode) 2 else 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (!listMode) Spacer(Modifier.height(TileTextGap))
    val author = entry.books.firstNotNullOfOrNull { it.value.author }.takeIf { !listMode }
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      if (!listMode) {
        Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(14.dp), tint = libraryAccent())
      }
      Text(
        when {
          finished > 0 && listMode -> pluralStringResource(StringsR.plurals.series_finished_count, count, finished, count)
          else -> pluralStringResource(StringsR.plurals.series_book_count, count, count)
        },
        style = if (listMode) MaterialTheme.typography.labelMedium else TileSubtitleStyle,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!author.isNullOrBlank()) {
        Text("·", style = TileSubtitleStyle, color = color)
        Text(author, style = TileSubtitleStyle, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

/** One segment per book, filled as far as that book has been heard; one shared bar when segments would be too thin. */
@Composable
private fun SeriesProgress(
  entry: LibraryEntry,
  modifier: Modifier = Modifier,
) {
  val progress = entry.books.map { if (it.value.finished) 1f else it.value.progress }
  val finished = entry.books.count { it.value.finished }
  val description = pluralStringResource(StringsR.plurals.series_finished_count, progress.size, finished, progress.size)
  val track = MaterialTheme.colorScheme.onSurface.copy(alpha = .10f)
  val fill = libraryAccent()
  Canvas(modifier.fillMaxWidth().semantics { contentDescription = description }) {
    val radius = CornerRadius(size.height / 2)
    val rtl = layoutDirection == LayoutDirection.Rtl
    fun bar(
      left: Float,
      width: Float,
      value: Float,
    ) {
      drawRoundRect(track, Offset(left, 0f), Size(width, size.height), radius)
      if (value > 0f) {
        val filled = width * value
        drawRoundRect(fill, Offset(if (rtl) left + width - filled else left, 0f), Size(filled, size.height), radius)
      }
    }
    val gap = (if (progress.size > 12) 1.dp else 3.dp).toPx()
    val width = (size.width - gap * (progress.size - 1)) / progress.size
    if (width < 2.dp.toPx()) {
      bar(0f, size.width, progress.average().toFloat())
      return@Canvas
    }
    progress.forEachIndexed { index, value ->
      val start = index * (width + gap)
      bar(if (rtl) size.width - start - width else start, width, value)
    }
  }
}

private const val SERIES_PREVIEW_COUNT = 3

/** Offsets are fractions of the stack frame, measured from its centre. */
private data class StackLayer(
  val scale: Float,
  val x: Float,
  val y: Float,
  val angle: Float,
)

private fun stackLayer(
  index: Int,
  count: Int,
  rtl: Boolean,
): StackLayer {
  val direction = if (rtl) -1f else 1f
  return when {
    count == 1 -> StackLayer(.85f, 0f, -.045f, 0f)
    count == 2 && index == 0 -> StackLayer(.81f, -.066f * direction, -.018f, 0f)
    count == 2 -> StackLayer(.74f, .069f * direction, -.068f, 6f * direction)
    index == 0 -> StackLayer(.79f, -.094f * direction, -.015f, 0f)
    index == 1 -> StackLayer(.735f, .018f * direction, -.065f, 3f * direction)
    else -> StackLayer(.664f, .11f * direction, -.123f, 6f * direction)
  }
}

@Composable
private fun SeriesCovers(
  entry: LibraryEntry,
  onFramePlacement: (LayoutCoordinates) -> Unit,
  portrait: Boolean,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val covers = entry.books.take(SERIES_PREVIEW_COUNT)
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val shape = RoundedCornerShape(if (compact) 13.dp else 17.dp)
  Box(modifier.onPlaced(onFramePlacement)) {
    // Paint back to front so the lead artwork stays fully visible.
    for (index in covers.indices.reversed()) {
      val layer = stackLayer(index, covers.size, rtl)
      Box(
        Modifier.matchParentSize().graphicsLayer {
          scaleX = layer.scale
          scaleY = layer.scale
          translationX = layer.x * size.width
          translationY = layer.y * size.height
          rotationZ = layer.angle
        }.testTag("${entry.key}:cover:$index")
          .shadow(if (compact) 4.dp else 7.dp, shape)
          .background(MaterialTheme.colorScheme.surfaceContainerHigh)
          .border(.8.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .66f), Color.White.copy(alpha = .12f))), shape),
      ) {
        PosterImage(
          book = covers[index].value,
          portrait = portrait,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
internal fun SeriesDetails(
  entry: LibraryEntry,
  layout: BookOverviewLayoutMode,
  booksPerRow: Int,
  origin: Rect,
  onPrepare: () -> Unit,
  onDismiss: () -> Unit,
  onEdit: () -> Unit,
  onBookClick: (BookId) -> Unit,
  onBookLongClick: (BookId) -> Unit,
  onShowAll: (() -> Unit)? = null,
) {
  // One clock moves complete book cards; no separate first-row, badge or label timelines.
  var opened by rememberSaveable { mutableStateOf(false) }
  var closing by remember { mutableStateOf(false) }
  var prepared by remember { mutableStateOf(false) }
  val gridState = rememberLazyGridState()
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val readyCovers = remember { mutableStateMapOf<String, Boolean>() }
  val reveal = remember { Animatable(if (opened) 1f else 0f) }
  val prepare by rememberUpdatedState(onPrepare)
  val dismissCallback by rememberUpdatedState(onDismiss)
  LaunchedEffect(closing) {
    if (!closing) {
      // Keep the source stack in place until the covers it shows have loaded (or failed), and give the
      // others, behind them as the cards set off, a moment to load before they fan out.
      suspend fun ready(books: (List<LazyGridItemInfo>) -> List<LazyGridItemInfo>) {
        snapshotFlow {
          val visible = gridState.layoutInfo.visibleItemsInfo
          visible.isNotEmpty() && books(visible).all { readyCovers[it.key] == true }
        }.first { it }
      }
      ready { visible -> visible.filter { it.index < SERIES_PREVIEW_COUNT } }
      withTimeoutOrNull(150) { ready { it } }
      prepared = true
      prepare()
    }
    reveal.animateTo(if (closing) 0f else 1f, seriesMotion())
    if (closing) dismissCallback() else opened = true
  }
  val dismiss = { closing = true }
  BackHandler(onBack = dismiss)
  val closeFocus = remember { FocusRequester() }
  LaunchedEffect(LocalInputModeManager.current.inputMode) { closeFocus.requestFocus() }
  BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    val panelHeight = maxHeight * 0.86f
    val dismissDistance = with(LocalDensity.current) { 72.dp.toPx() }
    val dismissVelocity = with(LocalDensity.current) { 125.dp.toPx() }
    val maxDrag = constraints.maxHeight.toFloat()
    val dragState = remember {
      AnchoredDraggableState(
        false,
        DraggableAnchors {
          false at 0f
          true at maxDrag
        },
      )
    }
    SideEffect {
      dragState.updateAnchors(
        DraggableAnchors {
          false at 0f
          true at maxDrag
        },
      )
    }
    val fling = remember(dragState, dismissDistance, dismissVelocity) {
      object : FlingBehavior {
        override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
          if (initialVelocity >= dismissVelocity || (initialVelocity > -dismissVelocity && dragState.requireOffset() >= dismissDistance)) {
            // Continue from the held position using the same return-to-stack animation as X and Back.
            closing = true
          } else {
            animate(dragState.requireOffset(), 0f, initialVelocity, seriesMotion()) { value, _ ->
              scrollBy(value - dragState.requireOffset())
            }
          }
          return 0f
        }
      }
    }
    Box(
      Modifier.matchParentSize().graphicsLayer {
        // A fading colour or caption needs no off-screen buffer; modulating alpha keeps every frame cheap.
        compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = if (prepared) reveal.value * (1f - dragState.requireOffset() / maxDrag) else 0f
      }
        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.48f))
        .clearAndSetSemantics {}.focusProperties { canFocus = false }
        // No ripple across the screen while the series closes.
        .clickable(interactionSource = null, indication = null, onClick = dismiss),
    )
    // Keep travelling cards in this panel's overlay, so dragging moves covers, badges and text together.
    Box(
      Modifier.fillMaxSize().anchoredDraggable(
        state = dragState,
        orientation = Orientation.Vertical,
        enabled = prepared && !closing && reveal.value == 1f,
        flingBehavior = fling,
      ),
    ) {
      SharedTransitionLayout(
        Modifier.fillMaxSize().offset { IntOffset(0, dragState.requireOffset().roundToInt()) }
          .graphicsLayer { alpha = if (prepared) 1f else 0f }
          .testTag(if (prepared) "series-revealed" else "series-preparing"),
      ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Surface(
            modifier = Modifier.safeDrawingPadding().padding(16.dp).widthIn(max = 720.dp).fillMaxWidth().heightIn(max = panelHeight)
              .testTag("series-details").semantics {
                paneTitle = entry.seriesName.orEmpty()
                dialog()
              }.focusProperties {
                onExit = { if (!closing) cancelFocusChange() }
              }.focusGroup(),
            shape = MaterialTheme.shapes.extraLarge,
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
          ) {
            Box {
              Box(
                Modifier.matchParentSize().graphicsLayer {
                  compositingStrategy = CompositingStrategy.ModulateAlpha
                  alpha = reveal.value
                }
                  .libraryMist(),
              )
              Column {
                Column(
                  Modifier.fillMaxWidth().testTag("series-drag-region").graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    alpha = reveal.value
                  },
                ) {
                  Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(32.dp, 4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant))
                  }
                  Row(
                    Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    IconButton(onClick = dismiss, enabled = !closing, modifier = Modifier.focusRequester(closeFocus)) {
                      Icon(
                        Icons.Outlined.Close,
                        stringResource(StringsR.string.close),
                        Modifier.libraryGlass(CircleShape).padding(8.dp).size(20.dp),
                      )
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                      Text(
                        entry.seriesName.orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        pluralStringResource(StringsR.plurals.series_book_count, entry.books.size, entry.books.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    IconButton(onClick = onEdit, enabled = prepared && !closing) {
                      Icon(
                        Icons.Outlined.Edit,
                        stringResource(StringsR.string.series_manage_all),
                        Modifier.libraryGlass(CircleShape).padding(8.dp).size(20.dp),
                      )
                    }
                  }
                  if (onShowAll != null) {
                    androidx.compose.material3.TextButton(onClick = onShowAll, enabled = prepared && !closing) {
                      Text(stringResource(StringsR.string.library_show_entire_series))
                    }
                  }
                }
                BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                  // The series opens in the library's own style: cropped Grid tiles, or posters for Books and List.
                  val grid = layout == BookOverviewLayoutMode.Grid
                  // Respect the chosen density, but leave room for readable titles at larger text sizes.
                  val columns = booksColumnCount(maxWidth, booksPerRow, LocalDensity.current.fontScale)
                  val compact = columns >= 3 && maxWidth / columns < 144.dp
                  var gridBounds by remember { mutableStateOf(Rect.Zero) }
                  LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    modifier = Modifier.fillMaxWidth().testTag("series-grid")
                      .onGloballyPositioned { gridBounds = Rect(it.positionInWindow(), it.size.toSize()) },
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    // Each tile adds 4dp on both sides. Keep the same 12dp gutter as the library.
                    verticalArrangement = Arrangement.spacedBy(if (grid) 12.dp else 0.dp),
                  ) {
                    itemsIndexed(entry.books, key = { _, book -> book.value.id.value }) { index, book ->
                      val layer = stackLayer(index, entry.books.size, rtl)
                      val label = seriesBookLabel(book.value, entry.seriesName.orEmpty())
                      var bounds by remember { mutableStateOf(Rect.Zero) }
                      // Measure the stationary slot, not the animated child, to avoid layout feedback.
                      Box(Modifier.onGloballyPositioned { bounds = Rect(it.positionInWindow(), it.size.toSize()) }) {
                        val itemModifier = Modifier.renderInSharedTransitionScopeOverlay(
                          zIndexInOverlay = (entry.books.size - index).toFloat(),
                          renderInOverlay = { reveal.value != 1f },
                        ).graphicsLayer {
                          // Each card starts on its book in the library's stack and travels to its slot.
                          val remaining = 1f - reveal.value
                          // At rest nothing moves: skip reading the positions, which change on every scroll frame.
                          if (remaining == 0f) {
                            alpha = 1f
                            rotationZ = 0f
                            scaleX = 1f
                            scaleY = 1f
                            translationX = 0f
                            translationY = 0f
                            return@graphicsLayer
                          }
                          // Both items inset their cover 4dp at the sides; posters sit a tile's padding from the top, Grid covers 4dp.
                          val top = (if (grid) 4.dp else BooksTileVerticalPadding).toPx()
                          val coverWidth = size.width - 8.dp.toPx()
                          val coverHeight = coverWidth / (if (grid) 1f else POSTER_ASPECT_RATIO)
                          val coverCenterY = top + coverHeight / 2f
                          if (!bounds.isEmpty && !origin.isEmpty && coverWidth > 0f) {
                            transformOrigin = TransformOrigin(0.5f, coverCenterY / size.height)
                            val target = origin.center + Offset(origin.width * layer.x, origin.height * layer.y)
                            scaleX = 1f + (origin.width * layer.scale / coverWidth - 1f) * remaining
                            scaleY = 1f + (origin.height * layer.scale / coverHeight - 1f) * remaining
                            rotationZ = layer.angle * remaining
                            alpha = if (index < SERIES_PREVIEW_COUNT) 1f else reveal.value
                            translationX = (target.x - bounds.center.x) * remaining
                            translationY = (target.y - bounds.top - coverCenterY) * remaining
                          }
                        }.drawWithContent {
                          // At rest the items are inside the scroll clip already; only the animation needs this.
                          if (reveal.value == 1f) {
                            drawContent()
                            return@drawWithContent
                          }
                          // Keep the moving edge rows clipped to the visible grid.
                          clipRect(
                            top = (gridBounds.top - bounds.top).coerceAtLeast(0f),
                            bottom = (gridBounds.bottom - bounds.top).coerceIn(0f, size.height),
                          ) { this@drawWithContent.drawContent() }
                        }.testTag("series-book:${book.value.id.value}")
                        val overline = label.part?.let { stringResource(StringsR.string.series_volume, it) }.orEmpty()
                        // The caption and progress fade in as each card lands.
                        val fade = Modifier.graphicsLayer {
                          compositingStrategy = CompositingStrategy.ModulateAlpha
                          alpha = reveal.value
                        }
                        val click: (BookId) -> Unit = { if (prepared && !closing) onBookClick(it) }
                        val longClick: (BookId) -> Unit = { if (prepared && !closing) onBookLongClick(it) }
                        if (grid) {
                          GridBookBody(
                            book.value,
                            modifier = itemModifier
                              .combinedClickable(onClick = { click(book.value.id) }, onLongClick = { longClick(book.value.id) })
                              .padding(4.dp),
                            coverModifier = Modifier.testTag("book-cover:${book.value.id.value}"),
                            detailsModifier = fade,
                            chipModifier = fade,
                            title = label.title,
                            overline = overline,
                            onCoverReady = { readyCovers[book.value.id.value] = true },
                            compact = compact,
                          )
                        } else {
                          BookshelfBook(
                            book.value,
                            onBookClick = click,
                            onBookLongClick = longClick,
                            sharedTransitionScope = null,
                            modifier = itemModifier.padding(horizontal = 4.dp),
                            coverModifier = Modifier.testTag("book-cover:${book.value.id.value}"),
                            detailsModifier = fade,
                            chipModifier = fade,
                            title = label.title,
                            overline = overline,
                            onCoverReady = { readyCovers[book.value.id.value] = true },
                            compact = compact,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

private fun <T> seriesMotion() = spring<T>(dampingRatio = 1f, stiffness = 400f)
