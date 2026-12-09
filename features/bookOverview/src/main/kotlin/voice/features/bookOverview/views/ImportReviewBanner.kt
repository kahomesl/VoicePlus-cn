package voice.features.bookOverview.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import voice.core.common.RetainedViewModel
import voice.core.data.folders.FolderType
import voice.core.logging.api.Logger
import voice.core.scanner.ImportReview
import voice.core.scanner.PendingImport
import voice.core.strings.R as StringsR

@Composable
internal fun ImportReviewBanner(review: ImportReview) {
  val pending by remember(review) { review.pending }.collectAsState(initial = null)
  val session = retain(review) { ImportReviewSession(review) }
  val candidates = pending ?: return
  if (candidates.isEmpty()) {
    LaunchedEffect(Unit) { session.dismiss() }
    return
  }
  Surface(
    onClick = { session.open = true },
    color = MaterialTheme.colorScheme.primaryContainer,
    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        pluralStringResource(StringsR.plurals.discovery_found, candidates.size, candidates.size),
        modifier = Modifier.weight(1f),
        style = MaterialTheme.typography.titleSmall,
      )
      Text(stringResource(StringsR.string.discovery_review), style = MaterialTheme.typography.labelLarge)
    }
  }
  if (session.open) ImportReviewSheet(candidates, session)
}

private class ImportReviewSession(private val review: ImportReview) : RetainedViewModel() {
  var open by mutableStateOf(false)
  var busy by mutableStateOf(false)
    private set
  var failed by mutableStateOf(false)
    private set
  var confirmIgnore by mutableStateOf(false)
  val selected = mutableStateMapOf<String, FolderType>()

  fun dismiss() {
    if (busy) return
    open = false
    failed = false
    confirmIgnore = false
    selected.clear()
  }

  fun submit(
    candidates: List<PendingImport>,
    ignore: Boolean,
  ) {
    val choices = candidates.mapNotNull { item -> selected[item.id]?.let { item.id to it } }.toMap()
    if (busy || choices.isEmpty()) return
    busy = true
    failed = false
    confirmIgnore = false
    scope.launch {
      try {
        if (ignore) review.ignore(choices.keys) else review.importSelected(choices)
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

private fun PendingImport.defaultMode() = if (isDirectory) FolderType.SingleFolder else FolderType.SingleFile

@Composable
private fun ImportReviewSheet(
  candidates: List<PendingImport>,
  session: ImportReviewSession,
) {
  val selectedCount = candidates.count { it.id in session.selected }
  val selectAllState = when (selectedCount) {
    0 -> ToggleableState.Off
    candidates.size -> ToggleableState.On
    else -> ToggleableState.Indeterminate
  }
  ModalBottomSheet(
    onDismissRequest = session::dismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    sheetGesturesEnabled = !session.busy,
  ) {
    Column(Modifier.fillMaxWidth()) {
      LazyColumn(Modifier.weight(1f, fill = false)) {
        item {
          Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(stringResource(StringsR.string.discovery_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = session::dismiss, enabled = !session.busy) { Text(stringResource(StringsR.string.discovery_later)) }
          }
          Row(
            modifier = Modifier.fillMaxWidth().triStateToggleable(
              state = selectAllState,
              enabled = !session.busy,
              role = Role.Checkbox,
              onClick = {
                if (selectAllState == ToggleableState.On) {
                  session.selected.clear()
                } else {
                  candidates.forEach { session.selected.putIfAbsent(it.id, it.defaultMode()) }
                }
              },
            ).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TriStateCheckbox(selectAllState, onClick = null, enabled = !session.busy)
            Text(stringResource(StringsR.string.discovery_select_all))
          }
        }
        items(candidates, key = { it.id }) { item ->
          HorizontalDivider()
          ImportReviewItem(
            item = item,
            mode = session.selected[item.id],
            enabled = !session.busy,
            onChange = { mode ->
              if (mode == null) session.selected.remove(item.id) else session.selected[item.id] = mode
            },
          )
        }
      }
      if (session.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
      if (session.failed) {
        Text(
          stringResource(StringsR.string.library_save_failed),
          Modifier.padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
          color = MaterialTheme.colorScheme.error,
        )
      }
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val enabled = selectedCount > 0 && !session.busy
        TextButton(onClick = { session.confirmIgnore = true }, enabled = enabled) { Text(stringResource(StringsR.string.discovery_ignore)) }
        Button(onClick = { session.submit(candidates, ignore = false) }, enabled = enabled) {
          Text(stringResource(StringsR.string.discovery_add, selectedCount))
        }
      }
    }
  }
  if (session.confirmIgnore && selectedCount > 0) {
    AlertDialog(
      onDismissRequest = { session.confirmIgnore = false },
      title = { Text(pluralStringResource(StringsR.plurals.discovery_ignore_title, selectedCount, selectedCount)) },
      text = { Text(stringResource(StringsR.string.discovery_ignore_detail)) },
      confirmButton = {
        TextButton(onClick = { session.submit(candidates, ignore = true) }) { Text(stringResource(StringsR.string.discovery_ignore)) }
      },
      dismissButton = {
        TextButton(onClick = { session.confirmIgnore = false }) { Text(stringResource(StringsR.string.dialog_cancel)) }
      },
    )
  }
}

@Composable
private fun ImportReviewItem(
  item: PendingImport,
  mode: FolderType?,
  enabled: Boolean,
  onChange: (FolderType?) -> Unit,
) {
  val checked = mode != null
  Row(
    Modifier.fillMaxWidth().toggleable(
      value = checked,
      enabled = enabled,
      role = Role.Checkbox,
      onValueChange = { onChange(if (it) item.defaultMode() else null) },
    ).padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
    Column {
      Text(item.name, style = MaterialTheme.typography.titleMedium)
      val count = pluralStringResource(StringsR.plurals.folder_type_file_count, item.fileCount, item.fileCount)
      Text(
        stringResource(StringsR.string.discovery_source, item.folderName, count),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
  if (item.isDirectory && mode != null) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.padding(start = 40.dp, end = 16.dp)) {
      TextButton(onClick = { expanded = true }, enabled = enabled) {
        Text(stringResource(mode.label()), Modifier.weight(1f, fill = false))
        Icon(Icons.Outlined.KeyboardArrowDown, stringResource(StringsR.string.discovery_change_grouping))
      }
      DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        listOf(FolderType.SingleFolder, FolderType.Root, FolderType.Author).forEach { choice ->
          DropdownMenuItem(
            text = { Text(stringResource(choice.label())) },
            onClick = {
              onChange(choice)
              expanded = false
            },
          )
        }
      }
    }
  }
}

private fun FolderType.label() = when (this) {
  FolderType.SingleFile, FolderType.SingleFolder -> StringsR.string.discovery_group_single
  FolderType.Root -> StringsR.string.discovery_group_children
  FolderType.Author -> StringsR.string.discovery_group_author
}
