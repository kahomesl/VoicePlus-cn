package voice.features.settings.views

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import voice.core.data.GridMode
import voice.core.data.ThemeColor
import voice.core.data.ThemeMode
import voice.core.ui.GlassSheet
import voice.core.ui.isDarkTheme
import voice.core.ui.libraryAccent
import voice.core.ui.voiceColorScheme
import voice.features.settings.SettingsListener
import voice.features.settings.SettingsViewState
import voice.core.strings.R as StringsR

@Composable
internal fun AppearanceSettingsRow(
  state: SettingsViewState,
  onClick: () -> Unit,
) {
  val layout = stringResource(state.gridMode.toLabelRes())
  val librarySummary = if (state.gridMode == GridMode.BOOKS || state.gridMode == GridMode.GRID) {
    stringResource(StringsR.string.settings_appearance_books_summary, layout, state.booksPerRow)
  } else {
    layout
  }
  val theme = stringResource(state.themeMode.toLabelRes())
  SettingsRow(
    icon = Icons.Outlined.Palette,
    tint = Color(0xFFB44CDF),
    title = stringResource(StringsR.string.settings_section_appearance),
    summary = stringResource(StringsR.string.settings_appearance_summary, theme, librarySummary),
    modifier = Modifier.clickable(onClick = onClick),
    showChevron = true,
  )
}

@Composable
internal fun AppearanceSettingsSheet(
  state: SettingsViewState,
  listener: SettingsListener,
  onDismiss: () -> Unit,
) {
  GlassSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      Modifier
        .verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = stringResource(StringsR.string.settings_section_appearance),
        modifier = Modifier.padding(start = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      SectionTitle(StringsR.string.appearance_theme)
      OptionRow(state.themeMode.ordinal, ThemeMode.entries.size, Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEach { mode ->
          OptionTile(
            selected = state.themeMode == mode,
            onClick = { listener.setThemeMode(mode) },
            modifier = Modifier.weight(1F),
          ) {
            Text(stringResource(mode.toLabelRes()), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
          }
        }
      }
      SectionTitle(StringsR.string.appearance_colour)
      Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        val dark = isDarkTheme()
        ThemeColor.entries.forEach { color ->
          ColourSwatch(
            modifier = Modifier.weight(1f),
            color = voiceColorScheme(color, dark).primary,
            label = stringResource(color.toLabelRes()),
            selected = state.themeColor == color,
            onClick = { listener.setThemeColor(color) },
          )
        }
      }
      SectionTitle(StringsR.string.pref_library_view)
      LibraryViewSettings(state, listener)
      BooksPerRowSettings(state, listener)
      SettingsGroup {
        SettingsToggle(
          icon = Icons.Outlined.WbSunny,
          tint = Color(0xFFE98528),
          title = stringResource(StringsR.string.appearance_cover_glow),
          summary = stringResource(StringsR.string.appearance_cover_glow_summary),
          checked = state.coverGlow,
          onCheckedChange = listener::setCoverGlow,
        )
      }
    }
  }
}

@Composable
private fun LibraryViewSettings(
  state: SettingsViewState,
  listener: SettingsListener,
) {
  val layouts = listOf(GridMode.LIST, GridMode.GRID, GridMode.BOOKS)
  OptionRow(layouts.indexOf(state.gridMode), layouts.size, Modifier.fillMaxWidth()) {
    layouts.forEach { mode ->
      OptionTile(
        selected = state.gridMode == mode,
        onClick = { listener.setLibraryView(mode) },
        modifier = Modifier.weight(1F),
      ) {
        Column(
          Modifier.padding(4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LibraryViewPicture(mode)
          Text(stringResource(mode.toLabelRes()), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
      }
    }
  }
}

@Composable
private fun BooksPerRowSettings(
  state: SettingsViewState,
  listener: SettingsListener,
) {
  // Books and Grid both fit two or three to a row.
  if (state.gridMode == GridMode.BOOKS || state.gridMode == GridMode.GRID) {
    Row(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        stringResource(StringsR.string.pref_books_per_row),
        modifier = Modifier.weight(1f),
        style = MaterialTheme.typography.bodyMedium,
      )
      OptionRow(selectedIndex = state.booksPerRow - 2, count = 2) {
        listOf(2, 3).forEach { count ->
          val label = stringResource(StringsR.string.books_per_row_count, count)
          OptionTile(
            selected = state.booksPerRow == count,
            onClick = { listener.setBooksPerRow(count) },
            modifier = Modifier.widthIn(min = 52.dp).semantics { contentDescription = label },
          ) {
            Text(count.toString(), modifier = Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}

/** A thumbnail of the library layout: list rows, a 2×2 grid or portraits. */
@Composable
private fun LibraryViewPicture(mode: GridMode) {
  Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
    when (mode) {
      GridMode.LIST -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) {
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            PictureBlock(10.dp, 10.dp)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
              PictureBlock(28.dp, 3.dp)
              PictureBlock(18.dp, 3.dp)
            }
          }
        }
      }
      GridMode.GRID -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(2) {
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(2) { PictureBlock(18.dp, 18.dp) }
          }
        }
      }
      GridMode.BOOKS, GridMode.FOLLOW_DEVICE -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(2) { PictureBlock(20.dp, 25.dp) }
      }
    }
  }
}

@Composable
private fun PictureBlock(
  width: Dp,
  height: Dp,
) {
  Box(Modifier.size(width, height).background(LocalContentColor.current.copy(alpha = 0.76F), RoundedCornerShape(3.dp)))
}

@Composable
private fun ColourSwatch(
  color: Color,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .height(52.dp)
      .clip(CircleShape)
      .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
      .semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      Modifier
        .size(42.dp)
        .border(2.dp, if (selected) color else Color.Transparent, CircleShape)
        .padding(4.dp)
        .background(color, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      if (selected) {
        Icon(
          imageVector = Icons.Outlined.Check,
          contentDescription = null,
          modifier = Modifier.size(19.dp),
          tint = if (color.luminance() > 0.45f) Color.Black else Color.White,
        )
      }
    }
  }
}

@Composable
private fun SectionTitle(text: Int) {
  Text(
    stringResource(text),
    modifier = Modifier.padding(start = 6.dp, top = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun OptionRow(
  selectedIndex: Int,
  count: Int,
  modifier: Modifier = Modifier,
  content: @Composable RowScope.() -> Unit,
) {
  val position by animateFloatAsState(
    selectedIndex.toFloat(),
    animationSpec = spring(dampingRatio = .92f, stiffness = 470f),
    label = "Appearance selection",
  )
  val fill = if (MaterialTheme.colorScheme.surface.luminance() < .4f) Color(0xFF40434C) else Color.White
  Row(
    modifier = modifier
      .selectableGroup()
      .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .07f), RoundedCornerShape(20.dp))
      .padding(4.dp)
      .drawBehind {
        val width = size.width / count
        val index = position.coerceIn(0f, count - 1f)
        val x = if (layoutDirection == LayoutDirection.Rtl) count - 1 - index else index
        drawRoundRect(fill, Offset(width * x, 0f), Size(width, size.height), CornerRadius(16.dp.toPx()))
      },
    verticalAlignment = Alignment.CenterVertically,
    content = content,
  )
}

@Composable
private fun OptionTile(
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Surface(
    selected = selected,
    onClick = onClick,
    modifier = modifier.heightIn(min = 48.dp),
    shape = RoundedCornerShape(16.dp),
    color = Color.Transparent,
    contentColor = if (selected) libraryAccent() else MaterialTheme.colorScheme.onSurfaceVariant,
  ) {
    Box(Modifier.padding(6.dp), contentAlignment = Alignment.Center) {
      content()
    }
  }
}

private fun ThemeMode.toLabelRes(): Int = when (this) {
  ThemeMode.SYSTEM -> StringsR.string.appearance_theme_system
  ThemeMode.LIGHT -> StringsR.string.appearance_theme_light
  ThemeMode.DARK -> StringsR.string.appearance_theme_dark
}

private fun ThemeColor.toLabelRes(): Int = when (this) {
  ThemeColor.DYNAMIC -> if (Build.VERSION.SDK_INT >= 31) {
    StringsR.string.appearance_colour_wallpaper
  } else {
    StringsR.string.appearance_colour_default
  }
  ThemeColor.TEAL -> StringsR.string.appearance_colour_teal
  ThemeColor.GREEN -> StringsR.string.appearance_colour_green
  ThemeColor.ORANGE -> StringsR.string.appearance_colour_orange
  ThemeColor.ROSE -> StringsR.string.appearance_colour_rose
  ThemeColor.BLUE -> StringsR.string.appearance_colour_blue
}
