package voice.features.bookOverview.views

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import voice.core.common.RetainedViewModel
import voice.core.data.folders.FolderType
import voice.core.data.folders.MissingAudio
import voice.core.data.folders.OverlapAction
import voice.core.logging.api.Logger
import voice.core.scanner.ImportReview
import voice.core.scanner.PendingImport
import voice.core.ui.GlassSheet
import voice.core.ui.libraryAccent
import voice.core.ui.libraryAction
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
import voice.features.bookOverview.bottomSheet.LibrarySheetContent
import voice.core.strings.R as StringsR

@Composable
internal fun ImportReviewBanner(
  review: ImportReview,
  onLocate: () -> Unit,
) {
  val pending by remember(review) { review.pending }.collectAsState(initial = null)
  val missing by remember(review) { review.missing }.collectAsState(initial = emptyList())
  val session = retain(review) { ImportReviewSession(review) }
  val candidates = pending ?: return
  if (candidates.isEmpty() && missing.isEmpty()) {
    LaunchedEffect(Unit) { session.dismiss() }
    return
  }
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
      .libraryGlass(RoundedCornerShape(22.dp))
      .semantics { liveRegion = LiveRegionMode.Polite }
      .clickable(role = Role.Button) { session.open = true }
      .padding(horizontal = 10.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    ImportIcon(directory = true)
    val conflicts = candidates.count { it.overlap != null }
    Text(
      if (conflicts == 0 && missing.isEmpty()) {
        pluralStringResource(StringsR.plurals.discovery_found, candidates.size, candidates.size)
      } else {
        stringResource(StringsR.string.scan_review_summary, candidates.size - conflicts, conflicts, missing.size)
      },
      modifier = Modifier.weight(1f),
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.Medium,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(stringResource(StringsR.string.discovery_review), style = MaterialTheme.typography.labelLarge, color = libraryAccent())
      Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = libraryAccent())
    }
  }
  if (session.open) ImportReviewSheet(candidates, missing, session, onLocate)
}

private class ImportReviewSession(private val review: ImportReview) : RetainedViewModel() {
  var open by mutableStateOf(false)
  var busy by mutableStateOf(false)
    private set
  var failed by mutableStateOf(false)
    private set
  var confirmIgnore by mutableStateOf(false)
  val selected = mutableStateMapOf<String, FolderType>()
  val modes = mutableStateMapOf<String, FolderType>()
  val resolutions = mutableStateMapOf<PendingImport, OverlapAction>()
  var mergeTitle by mutableStateOf<String?>(null)

  fun choose(
    item: PendingImport,
    mode: FolderType?,
  ) {
    if (!item.isDirectory) mergeTitle = null
    if (mode == null) {
      selected.remove(item.id)
    } else {
      selected[item.id] = mode
      if (item.isDirectory) modes[item.id] = mode
    }
  }

  fun dismiss() {
    if (busy) return
    open = false
    failed = false
    confirmIgnore = false
    selected.clear()
    modes.clear()
    resolutions.clear()
    mergeTitle = null
  }

  fun submit(
    candidates: List<PendingImport>,
    ignore: Boolean,
    expectedBooks: Int? = null,
  ) {
    val choices = candidates.mapNotNull { item -> selected[item.id]?.let { item.id to it } }.toMap()
    if (busy || choices.isEmpty()) return
    val title = mergeTitle
    val actions = candidates.mapNotNull { item -> resolutions[item]?.let { item.id to it } }.toMap()
    busy = true
    failed = false
    confirmIgnore = false
    scope.launch {
      try {
        if (ignore) {
          review.ignore(choices.keys)
        } else {
          review.importSelected(choices, title, expectedBooks, actions, candidates.associateBy { it.id })
        }
        busy = false
        dismiss()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Logger.w(e, "Could not save the import review")
        failed = true
      } finally {
        busy = false
      }
    }
  }
}

@Composable
private fun ImportReviewSheet(
  candidates: List<PendingImport>,
  missing: List<MissingAudio>,
  session: ImportReviewSession,
  onLocate: () -> Unit,
) {
  val chosen = candidates.filter { it.id in session.selected }
  val loose = chosen.filterNot { it.isDirectory }
  val selectedCount = chosen.size
  val canMerge = loose.size >= 2 && loose.all {
    it.overlap == null && it.source == loose.first().source && it.sourceType == loose.first().sourceType
  }
  val resolved = chosen.all { it.overlap == null || it in session.resolutions }
  val mergeTitle = session.mergeTitle
  val bookCount = chosen.sumOf { item -> item.countFor(session.selected.getValue(item.id)) ?: 0 } -
    if (mergeTitle == null) 0 else loose.size - 1
  var naming by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(candidates) {
    // Never carry a confirmation across a scan that removed a selected file.
    if (selectedCount != session.selected.size) {
      val ids = candidates.mapTo(mutableSetOf()) { it.id }
      for (id in session.selected.keys.toList()) {
        if (id !in ids) session.selected.remove(id)
      }
      session.mergeTitle = null
      session.confirmIgnore = false
      naming = false
    }
  }
  val selectAllState = when (selectedCount) {
    0 -> ToggleableState.Off
    candidates.size -> ToggleableState.On
    else -> ToggleableState.Indeterminate
  }
  val colors = MaterialTheme.colorScheme
  val accent = libraryAccent()
  val window = LocalWindowInfo.current.containerSize
  val compact = with(LocalDensity.current) { window.width.toDp() / fontScale < 360.dp }
  val short = with(LocalDensity.current) { window.height.toDp() / fontScale < 430.dp }
  val mergeActions: @Composable () -> Unit = {
    if (candidates.count { !it.isDirectory } > 1) {
      val message = when {
        loose.size < 2 -> stringResource(StringsR.string.discovery_merge_hint)
        !canMerge -> stringResource(StringsR.string.discovery_merge_source)
        mergeTitle == null -> pluralStringResource(StringsR.plurals.discovery_merge_files, loose.size, loose.size)
        else -> pluralStringResource(StringsR.plurals.discovery_merged, loose.size, loose.size, mergeTitle)
      }
      val wrap = canMerge && (compact || mergeTitle != null)
      // The same audio glyph links this summary to loose tracks, independent of the folder choices.
      val summary: @Composable (Modifier) -> Unit = { modifier ->
        Row(
          modifier.padding(vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Icon(Icons.Rounded.GraphicEq, null, Modifier.size(20.dp), tint = accent)
          Text(
            message,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = if (canMerge) colors.onSurface else colors.onSurfaceVariant,
            fontWeight = if (canMerge) FontWeight.Medium else FontWeight.Normal,
          )
        }
      }
      Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).animateContentSize(tween(180))) {
        if (wrap) summary(Modifier.fillMaxWidth())
        Row(
          Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (!wrap) summary(Modifier.weight(1f))
          if (canMerge) {
            ImportButton(
              label = stringResource(if (mergeTitle == null) StringsR.string.discovery_merge else StringsR.string.discovery_merge_edit),
              modifier = if (wrap) Modifier.weight(1f) else Modifier,
              enabled = !session.busy,
              onClick = { naming = true },
            )
            if (mergeTitle != null) {
              ImportButton(
                label = stringResource(StringsR.string.discovery_split),
                modifier = Modifier.weight(1f),
                enabled = !session.busy,
                onClick = { session.mergeTitle = null },
              )
            }
          }
        }
      }
    }
  }
  GlassSheet(
    onDismissRequest = session::dismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    sheetGesturesEnabled = !session.busy,
    dragHandle = null,
  ) {
    LibrarySheetContent {
      LazyColumn(Modifier.weight(1f, fill = false)) {
        item {
          Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              stringResource(if (missing.isNotEmpty()) StringsR.string.scan_review_title else StringsR.string.discovery_title),
              Modifier.weight(1f).semantics { heading() },
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = session::dismiss, enabled = !session.busy) {
              Box(Modifier.size(36.dp).libraryGlass(CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, stringResource(StringsR.string.discovery_later), Modifier.size(20.dp))
              }
            }
          }
        }
        if (missing.isNotEmpty()) {
          item {
            Text(
              stringResource(StringsR.string.scan_review_missing),
              Modifier.padding(horizontal = 20.dp),
              style = MaterialTheme.typography.bodyMedium,
            )
            ImportButton(
              stringResource(StringsR.string.scan_review_locate),
              onClick = {
                session.dismiss()
                onLocate()
              },
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
              enabled = !session.busy,
            )
          }
          items(missing) { book ->
            Text(
              stringResource(StringsR.string.scan_missing_file, book.name, book.count, book.first),
              modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp),
              style = MaterialTheme.typography.bodyMedium,
              color = colors.onSurfaceVariant,
            )
          }
        }
        if (candidates.isNotEmpty()) {
          item {
            Row(
              modifier = Modifier.fillMaxWidth().triStateToggleable(
                state = selectAllState,
                enabled = !session.busy,
                role = Role.Checkbox,
                onClick = {
                  session.mergeTitle = null
                  if (selectAllState == ToggleableState.On) {
                    session.selected.clear()
                  } else {
                    candidates.forEach { session.selected.putIfAbsent(it.id, session.modes[it.id] ?: it.reviewMode()) }
                  }
                },
              ).heightIn(min = 48.dp).padding(horizontal = 20.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                stringResource(StringsR.string.discovery_summary, selectedCount, candidates.size),
                Modifier.weight(1f),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
              )
              Text(
                stringResource(
                  if (selectAllState == ToggleableState.On) {
                    StringsR.string.discovery_clear
                  } else {
                    StringsR.string.discovery_select_all
                  },
                ),
                color = accent,
                style = MaterialTheme.typography.labelLarge,
              )
              ImportMark(selectAllState)
            }
          }
        }
        items(candidates, key = { it.id }) { item ->
          ImportReviewItem(
            item = item,
            checked = item.id in session.selected,
            mode = session.modes[item.id] ?: item.reviewMode(),
            compact = compact,
            enabled = !session.busy,
            onChange = { mode -> session.choose(item, mode) },
            resolution = session.resolutions[item],
            onResolve = { resolution ->
              session.resolutions[item] = resolution
              session.choose(item, item.reviewMode())
            },
          )
        }
        if (short) item { mergeActions() }
      }
      if (!short) mergeActions()
      if (session.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent)
      if (session.failed) {
        Text(
          stringResource(StringsR.string.discovery_retry),
          Modifier.padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
          color = colors.error,
        )
      }
      if (candidates.isNotEmpty()) {
        Row(
          Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val enabled = selectedCount > 0 && !session.busy
          Box(
            Modifier.weight(1f).clip(CircleShape)
              .clickable(enabled = enabled, role = Role.Button) { session.confirmIgnore = true }
              .heightIn(min = 48.dp).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              stringResource(StringsR.string.discovery_ignore),
              color = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else .48f),
              style = MaterialTheme.typography.labelLarge,
              textAlign = TextAlign.Center,
            )
          }
          ImportButton(
            label = pluralStringResource(StringsR.plurals.discovery_add, bookCount, bookCount),
            modifier = Modifier.weight(2.5f).semantics { liveRegion = LiveRegionMode.Polite },
            primary = true,
            enabled = enabled && resolved && bookCount > 0 && (mergeTitle == null || canMerge),
            onClick = { session.submit(candidates, ignore = false, expectedBooks = bookCount) },
          )
        }
      }
    }
  }
  if (naming && canMerge) {
    var title by rememberSaveable {
      val prefix = loose.map { it.name }.reduce { a, b -> a.commonPrefixWith(b) }
        .trimEnd { it.isDigit() || it.isWhitespace() || it in "-_.第（(" }
      mutableStateOf(mergeTitle ?: prefix.takeIf { it.length >= 2 } ?: loose.first().folderName)
    }
    ImportDialog(
      title = stringResource(StringsR.string.discovery_merge),
      message = pluralStringResource(StringsR.plurals.discovery_merge_info, loose.size, loose.size),
      onDismiss = { naming = false },
      confirm = stringResource(StringsR.string.dialog_confirm),
      enabled = title.isNotBlank(),
      onConfirm = {
        session.mergeTitle = title.trim()
        naming = false
      },
    ) {
      TextField(
        value = title,
        onValueChange = { title = it },
        modifier = Modifier.fillMaxWidth().libraryGlass(MaterialTheme.shapes.medium),
        label = { Text(stringResource(StringsR.string.discovery_merge_name)) },
        singleLine = true,
        colors = TextFieldDefaults.colors(
          focusedContainerColor = Color.Transparent,
          unfocusedContainerColor = Color.Transparent,
          focusedIndicatorColor = Color.Transparent,
          unfocusedIndicatorColor = Color.Transparent,
          focusedLabelColor = accent,
          cursorColor = accent,
        ),
      )
    }
  }
  if (session.confirmIgnore && selectedCount > 0) {
    ImportDialog(
      title = pluralStringResource(StringsR.plurals.discovery_ignore_title, selectedCount, selectedCount),
      message = stringResource(StringsR.string.discovery_ignore_detail),
      onDismiss = { session.confirmIgnore = false },
      confirm = stringResource(StringsR.string.discovery_ignore),
      onConfirm = { session.submit(candidates, ignore = true) },
    )
  }
}

@Composable
private fun ImportReviewItem(
  item: PendingImport,
  checked: Boolean,
  mode: FolderType,
  compact: Boolean,
  enabled: Boolean,
  onChange: (FolderType?) -> Unit,
  resolution: OverlapAction?,
  onResolve: (OverlapAction) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val accent = libraryAccent()
  val shape = RoundedCornerShape(22.dp)
  val outline by animateColorAsState(
    accent.copy(alpha = if (checked) .31f else 0f),
    tween(160),
    label = "Import selection",
  )
  Column(
    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp).libraryGlass(shape)
      .border(1.dp, outline, shape),
  ) {
    Row(
      Modifier.fillMaxWidth().toggleable(
        value = checked,
        enabled = enabled,
        role = Role.Checkbox,
        onValueChange = { onChange(if (it) mode else null) },
      ).padding(horizontal = 14.dp, vertical = 11.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ImportIcon(item.isDirectory)
      Column(Modifier.weight(1f)) {
        Text(item.name, style = MaterialTheme.typography.titleMedium)
        val count = pluralStringResource(StringsR.plurals.folder_type_file_count, item.fileCount, item.fileCount)
        Text(
          stringResource(StringsR.string.discovery_source, item.folderName, count),
          style = MaterialTheme.typography.bodySmall,
          color = colors.onSurfaceVariant,
        )
      }
      ImportMark(ToggleableState(checked))
    }
    if (item.overlap != null) {
      OverlapChoices(item, resolution.takeIf { checked }, enabled, onResolve)
    } else if (item.isDirectory) {
      HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = colors.onSurface.copy(alpha = 0.10f))
      Column(Modifier.selectableGroup().padding(7.dp)) {
        for (choice in listOf(FolderType.SingleFolder, FolderType.Root, FolderType.Author)) {
          val count = item.countFor(choice) ?: continue
          if (count == 0) continue
          val selected = checked && mode == choice
          val recommended = choice == item.recommended
          val highlight by animateColorAsState(
            accent.copy(alpha = if (selected) .10f else 0f),
            tween(170),
            label = "Import grouping",
          )
          val dot by animateFloatAsState(if (selected) 1f else 0f, tween(150), label = "Selected grouping")
          Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
              .background(highlight)
              .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = { onChange(choice) })
              .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              Modifier.size(17.dp).border(1.5.dp, if (selected) accent else colors.onSurface.copy(alpha = 0.30f), CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                Modifier.size(9.dp).graphicsLayer {
                  scaleX = dot
                  scaleY = dot
                }.background(accent, CircleShape),
              )
            }
            val estimate = pluralStringResource(StringsR.plurals.discovery_count, count, count)
            Column(Modifier.weight(1f)) {
              Text(
                stringResource(choice.label()),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
              )
              if (compact) {
                Text(
                  estimate,
                  color = if (selected) accent else colors.onSurfaceVariant,
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
            if (recommended) {
              Text(
                stringResource(StringsR.string.folder_mode_guess),
                Modifier.widthIn(max = if (compact) 84.dp else 102.dp)
                  .background(accent.copy(alpha = 0.12f), CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                textAlign = TextAlign.Center,
              )
            }
            if (!compact) {
              Text(
                estimate,
                color = if (selected) accent else colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }
        }
      }
    }
  }
}

private fun PendingImport.reviewMode() = if (overlap != null && isDirectory) FolderType.SingleFolder else recommended

@Composable
private fun OverlapChoices(
  item: PendingImport,
  selected: OverlapAction?,
  enabled: Boolean,
  onResolve: (OverlapAction) -> Unit,
) {
  val match = item.overlap ?: return
  val accent = libraryAccent()
  val style = MaterialTheme.typography
  val seconds = match.positionMs / 1_000
  val time = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
  val remaining = item.fileCount - match.matched
  Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp).selectableGroup()) {
    Text(
      if (match.moved) {
        stringResource(StringsR.string.scan_match_moved, match.title)
      } else {
        stringResource(StringsR.string.scan_match_existing, match.title, match.matched, remaining)
      },
      style = style.bodyMedium,
      color = accent,
    )
    Text(match.files.joinToString(" · "), style = style.bodySmall)
    if (match.previousId != null) {
      Text(stringResource(StringsR.string.scan_resume_position, match.chapter, time), style = style.bodySmall)
    }
    val options = buildList {
      if (match.previousId != null) {
        val label = if (match.moved) StringsR.string.scan_link else StringsR.string.scan_merge_existing
        add(OverlapAction.Link to stringResource(label))
      }
      if (remaining > 0 && !match.moved) {
        add(OverlapAction.NewTracks to stringResource(StringsR.string.scan_only_new, remaining))
      }
      add(OverlapAction.Separate to stringResource(StringsR.string.scan_keep_both))
    }
    for ((action, label) in options) {
      val active = selected == action
      Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
          .background(if (active) accent.copy(alpha = .10f) else Color.Transparent)
          .selectable(active, enabled = enabled, role = Role.RadioButton, onClick = { onResolve(action) })
          .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
      ) {
        ImportMark(ToggleableState(active))
        Text(label, style = style.bodyMedium)
      }
    }
  }
}

@Composable
private fun ImportIcon(directory: Boolean) {
  val tones = if (directory) listOf(Color(0xFF66C6FF), Color(0xFF116FFA)) else listOf(Color(0xFF9E91FF), Color(0xFF5B48E5))
  Box(
    Modifier.size(36.dp).background(Brush.verticalGradient(tones), RoundedCornerShape(11.dp)),
    contentAlignment = Alignment.Center,
  ) {
    Icon(if (directory) Icons.Rounded.Folder else Icons.Rounded.GraphicEq, null, Modifier.size(23.dp), tint = Color.White)
  }
}

@Composable
private fun ImportMark(state: ToggleableState) {
  val ring = Modifier.size(23.dp)
  if (state == ToggleableState.Off) {
    Box(ring.border(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f), CircleShape))
  } else {
    Icon(
      if (state == ToggleableState.On) Icons.Rounded.Check else Icons.Rounded.Remove,
      contentDescription = null,
      modifier = ring.libraryAction(CircleShape).padding(3.dp),
      tint = Color.White,
    )
  }
}

@Composable
private fun ImportButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  primary: Boolean = false,
  enabled: Boolean = true,
) {
  Box(
    modifier.alpha(if (enabled) 1f else 0.48f)
      .then(if (primary) Modifier.libraryAction(CircleShape) else Modifier.libraryGlass(CircleShape))
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
      .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      label,
      color = if (primary) Color.White else libraryAccent(),
      textAlign = TextAlign.Center,
      style = MaterialTheme.typography.labelLarge,
    )
  }
}

@Composable
private fun ImportDialog(
  title: String,
  message: String,
  onDismiss: () -> Unit,
  confirm: String,
  onConfirm: () -> Unit,
  enabled: Boolean = true,
  content: @Composable () -> Unit = {},
) {
  Dialog(onDismissRequest = onDismiss) {
    Column(
      Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp)).libraryMist()
        .verticalScroll(rememberScrollState()).padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(title, Modifier.semantics { heading() }, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
      Text(
        message,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
      )
      content()
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ImportButton(stringResource(StringsR.string.dialog_cancel), onDismiss, Modifier.weight(1f))
        ImportButton(confirm, onConfirm, Modifier.weight(1f), primary = true, enabled = enabled)
      }
    }
  }
}

private fun FolderType.label() = when (this) {
  FolderType.SingleFile, FolderType.SingleFolder -> StringsR.string.discovery_group_single
  FolderType.Root -> StringsR.string.discovery_group_children
  FolderType.Author -> StringsR.string.discovery_group_author
}
