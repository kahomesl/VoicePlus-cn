package voice.features.playbackScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import voice.core.ui.GlassSheet
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.features.playbackScreen.view.ReaderSearch
import voice.core.strings.R as StringsR

@Composable
internal fun SelectChapterDialog(
  dialogState: BookPlayDialogViewState.SelectChapterDialog,
  viewModel: BookPlayViewModel,
) {
  GlassSheet(
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    onDismissRequest = { viewModel.dismissDialog() },
    content = {
      val accent = libraryAccent()
      val numberStyle = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
      var query by rememberSaveable { mutableStateOf("") }
      val selectedIndex = remember(dialogState) { dialogState.items.indexOfFirst { it.active } }
      val matches = remember(dialogState, query) {
        if (query.isBlank()) dialogState.items else dialogState.items.filter { it.matches(query) }
      }
      // -1 because we want to show the previous chapter on the screen
      val initialFirstVisibleItemIndex = (selectedIndex - 1).coerceAtLeast(0)
      Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          stringResource(StringsR.string.chapter_editor_chapters),
          modifier = Modifier.weight(1f).semantics { heading() },
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        if (selectedIndex >= 0) {
          Text(
            stringResource(StringsR.string.playback_chapter_counter, selectedIndex + 1, dialogState.items.size),
            modifier = Modifier.background(accent.copy(alpha = .10f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            color = accent,
          )
        }
      }
      ReaderSearch(
        query,
        stringResource(StringsR.string.chapter_search_hint),
        onChange = { query = it },
        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
      )
      val listState = key(query) { rememberLazyListState(if (query.isBlank()) initialFirstVisibleItemIndex else 0) }
      LazyColumn(
        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).libraryGlass(RoundedCornerShape(24.dp)),
        contentPadding = PaddingValues(6.dp),
        state = listState,
        content = {
          if (matches.isEmpty()) {
            item { Text(stringResource(StringsR.string.caption_no_results), Modifier.padding(16.dp)) }
          }
          items(matches, key = { it.number }) { chapter ->
            val isCurrentChapter = chapter.active
            val description = stringResource(StringsR.string.playback_current_chapter)
            val backgroundColor = if (chapter.active) {
              accent.copy(alpha = .11f)
            } else {
              Color.Transparent
            }
            ListItem(
              colors = ListItemDefaults.colors(containerColor = backgroundColor),
              modifier = Modifier
                .padding(vertical = 1.dp)
                .clip(shape = RoundedCornerShape(18.dp))
                .semantics {
                  selected = chapter.active
                  if (isCurrentChapter) contentDescription = description
                }
                .clickable {
                  viewModel.onChapterClick(number = chapter.number)
                },
              headlineContent = {
                Text(
                  text = chapter.name,
                  color = if (isCurrentChapter) accent else MaterialTheme.colorScheme.onSurface,
                  fontWeight = if (isCurrentChapter) FontWeight.SemiBold else FontWeight.Normal,
                  style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                )
              },
              leadingContent = {
                Text(
                  text = chapter.number.toString(),
                  modifier = Modifier.widthIn(min = 22.dp),
                  style = numberStyle,
                  textAlign = TextAlign.Center,
                  color = if (isCurrentChapter) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              },
              trailingContent = {
                Text(
                  text = chapter.time,
                  style = numberStyle,
                  color = if (isCurrentChapter) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              },
            )
          }
        },
      )
    },
  )
}
