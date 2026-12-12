package voice.features.bookOverview.views

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import voice.core.data.LibraryShelf
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.features.bookOverview.shelves.LibrarySection
import voice.core.strings.R as StringsR

@Composable
internal fun LibrarySection.title(): String = when {
  upNext -> stringResource(StringsR.string.up_next)
  projection -> stringResource(StringsR.string.book_header_current)
  id == LibraryShelf.OTHER -> stringResource(StringsR.string.library_other)
  else -> shelf!!.name
}

/** A quiet heading, with organisation controls kept out of the book tiles. [onOpen] makes the whole heading a link instead. */
@Composable
internal fun ShelfHeader(
  title: String,
  count: Int?,
  expanded: Boolean,
  onToggle: (() -> Unit)?,
  onMenu: (() -> Unit)?,
  modifier: Modifier = Modifier,
  dropActive: Boolean = false,
  onOpen: (() -> Unit)? = null,
) {
  val listening = onToggle == null && onMenu == null && onOpen == null
  val expandedLabel = stringResource(if (expanded) StringsR.string.library_expanded else StringsR.string.library_collapsed)
  val container by animateColorAsState(
    if (dropActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
    label = "Shelf drop target",
  )
  Row(modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(container), verticalAlignment = Alignment.CenterVertically) {
    Row(
      Modifier.weight(1f).heightIn(min = if (listening) 34.dp else 48.dp).then(
        when {
          onToggle != null -> Modifier.semantics { stateDescription = expandedLabel }.clickable(role = Role.Button, onClick = onToggle)
          onOpen != null -> Modifier.clickable(role = Role.Button, onClick = onOpen)
          else -> Modifier
        },
      ),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val accent = libraryAccent()
      if (listening) {
        Canvas(Modifier.padding(end = 7.dp).size(20.dp)) {
          listOf(.33f, .71f, 1f, .54f, .32f).forEachIndexed { index, length ->
            val x = (index + .5f) * size.width / 5f
            val y = length * size.height * .4f
            drawLine(accent, Offset(x, center.y - y), Offset(x, center.y + y), 2.6.dp.toPx(), StrokeCap.Round)
          }
        }
      }
      Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
        Text(
          title,
          modifier = Modifier.weight(1f, fill = false).semantics { heading() },
          style = if (listening) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (count != null) {
          Text(
            pluralStringResource(StringsR.plurals.series_book_count, count, count),
            modifier = Modifier.padding(horizontal = 9.dp).widthIn(max = 112.dp)
              .background(accent.copy(alpha = .10f), CircleShape).padding(horizontal = 9.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      if (onToggle != null) {
        val angle by animateFloatAsState(if (expanded) 180f else 0f, label = "Shelf expansion")
        Icon(Icons.Outlined.ExpandMore, null, Modifier.rotate(angle), tint = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      if (onOpen != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (onMenu != null) {
      IconButton(onClick = onMenu) {
        Icon(
          Icons.Outlined.MoreHoriz,
          stringResource(StringsR.string.library_organise_shelf, title),
          Modifier.libraryGlass(CircleShape).padding(6.dp).size(20.dp),
        )
      }
    }
  }
}
