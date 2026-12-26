package voice.features.settings.views

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import voice.core.common.rootGraphAs
import voice.core.data.GridMode
import voice.core.data.LockscreenSecondaryTextMode
import voice.core.data.LockscreenSliderMode
import voice.core.data.OfflineMode
import voice.core.ui.GlassAlertDialog
import voice.core.ui.GlassTopAppBar
import voice.core.ui.VoiceTheme
import voice.core.ui.libraryMist
import voice.features.settings.SettingsListener
import voice.features.settings.SettingsViewEffect
import voice.features.settings.SettingsViewModel
import voice.features.settings.SettingsViewState
import voice.features.settings.views.sleeptimer.AutoSleepTimerDurationDialog
import voice.features.settings.views.sleeptimer.SleepTimerCard
import voice.navigation.Destination
import voice.navigation.NavEntryProvider
import voice.core.strings.R as StringsR

@Composable
@Preview
private fun SettingsPreview() {
  VoiceTheme {
    Settings(
      SettingsViewState.preview(),
      SettingsListener.noop(),
    )
  }
}

@Composable
private fun Settings(
  viewState: SettingsViewState,
  listener: SettingsListener,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  var showUpdate by remember { mutableStateOf(false) }
  val context = LocalContext.current
  val offline by OfflineMode.enabled.collectAsState()
  var showAppearanceSettings by rememberSaveable { mutableStateOf(false) }
  Scaffold(
    modifier = Modifier.libraryMist().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = Color.Transparent,
    snackbarHost = {
      SnackbarHost(hostState = snackbarHostState)
    },
    topBar = {
      GlassTopAppBar(
        scrollBehavior = scrollBehavior,
        title = {
          Text(stringResource(StringsR.string.action_settings))
        },
        navigationIcon = {
          IconButton(
            onClick = {
              listener.close()
            },
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
              contentDescription = stringResource(StringsR.string.close),
            )
          }
        },
      )
    },
  ) { contentPadding ->
    LazyColumn(
      modifier = Modifier.padding(contentPadding),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
      item(key = "top") {
        SettingsGroup {
          SettingsRow(
            icon = Icons.Outlined.BarChart,
            tint = Color(0xFFEC7034),
            title = stringResource(StringsR.string.listening_stats),
            summary = stringResource(StringsR.string.settings_listening_stats_summary),
            modifier = Modifier.clickable { listener.openListeningStats() },
            showChevron = true,
          )
          SettingsDivider()
          AppearanceSettingsRow(viewState) {
            showAppearanceSettings = true
          }
          SettingsDivider()
          AppLanguageSettings()
        }
      }

      item(key = "library") {
        SettingsSection(stringResource(StringsR.string.settings_section_library)) {
          SettingsGroup {
            SettingsRow(
              icon = Icons.Outlined.FolderOpen,
              tint = Color(0xFF2485F5),
              title = stringResource(StringsR.string.backup_title),
              summary = stringResource(StringsR.string.settings_backup_summary),
              modifier = Modifier.clickable { listener.openBackup() },
              showChevron = true,
            )
            SettingsDivider()
            SettingsRow(
              icon = Icons.Outlined.Refresh,
              tint = Color(0xFF12A886),
              title = stringResource(StringsR.string.rescan),
              summary = stringResource(
                if (viewState.scanningLibrary) StringsR.string.library_scan_running else StringsR.string.library_scan_summary,
              ),
              modifier = Modifier.clickable(enabled = !viewState.scanningLibrary, onClick = listener::rescanLibrary),
            )
            SettingsDivider()
            SettingsToggle(
              icon = Icons.Outlined.CloudOff,
              tint = Color(0xFF008F89),
              title = stringResource(StringsR.string.offline_mode_title),
              summary = stringResource(StringsR.string.offline_mode_summary),
              checked = offline,
              onCheckedChange = { OfflineMode.set(context, it) },
            )
            SettingsDivider()
            SettingsRow(
              icon = Icons.Outlined.CloudDownload,
              tint = Color(0xFF168BDA),
              title = stringResource(StringsR.string.settings_librivox_downloads),
              summary = stringResource(StringsR.string.settings_librivox_downloads_summary),
              modifier = Modifier.clickable(onClick = listener::openLibriVoxDownloads),
              showChevron = true,
            )
            SettingsDivider()
            if (viewState.showFolderPickerEntry) {
              SettingsRow(
                icon = Icons.Outlined.Book,
                tint = Color(0xFFE99023),
                title = stringResource(StringsR.string.audiobook_folders_title),
                summary = stringResource(StringsR.string.pref_audiobook_folders_explanation),
                modifier = Modifier.clickable { listener.openFolderPicker() },
                showChevron = true,
              )
              SettingsDivider()
            }
            SettingsRow(
              icon = Icons.Outlined.VisibilityOff,
              tint = Color(0xFF697383),
              title = stringResource(StringsR.string.hidden_books),
              modifier = Modifier.clickable { listener.openHiddenBooks() },
              showChevron = true,
            )
            SettingsDivider()
            SettingsToggle(
              icon = Icons.Outlined.TextFields,
              tint = Color(0xFF5758D7),
              title = stringResource(StringsR.string.pref_ignore_file_tags),
              summary = stringResource(StringsR.string.pref_file_titles_summary),
              checked = viewState.ignoreFileTags,
              onCheckedChange = listener::setIgnoreFileTags,
              infoLabel = stringResource(StringsR.string.pref_ignore_file_tags_more_info),
              onInfo = listener::onIgnoreFileTagsInfoClick,
            )
          }
        }
      }

      item(key = "playback") {
        SettingsSection(stringResource(StringsR.string.settings_section_playback)) {
          SettingsGroup {
            SeekTimeRow(viewState.seekTimeInSeconds, listener::onSeekAmountRowClick)
            SettingsDivider()
            AutoRewindRow(viewState.autoRewindInSeconds, listener::onAutoRewindRowClick)
            SettingsDivider()
            MediaButtonActionRow(
              title = stringResource(StringsR.string.pref_media_button_double_click),
              currentAction = viewState.mediaButtonDoubleClickAction,
              onClick = listener::onMediaButtonDoubleClickRowClick,
            )
            SettingsDivider()
            MediaButtonActionRow(
              title = stringResource(StringsR.string.pref_media_button_triple_click),
              currentAction = viewState.mediaButtonTripleClickAction,
              onClick = listener::onMediaButtonTripleClickRowClick,
            )
          }
        }
      }

      item(key = "sleep_timer") {
        SettingsSection(stringResource(StringsR.string.settings_section_sleep_timer)) {
          SettingsGroup {
            SleepTimerCard(
              autoSleepTimer = viewState.autoSleepTimer,
              autoResetEnabled = viewState.sleepTimerAutoResetEnabled,
              listener = listener,
            )
          }
        }
      }

      item(key = "lockscreen") {
        SettingsSection(stringResource(StringsR.string.settings_section_lockscreen)) {
          SettingsGroup {
            LockscreenSliderRow(
              currentMode = viewState.lockscreenSliderMode,
              onClick = listener::onLockscreenSliderRowClick,
            )
            SettingsDivider()
            LockscreenSecondaryTextRow(
              currentMode = viewState.lockscreenSecondaryTextMode,
              onClick = listener::onLockscreenSecondaryTextRowClick,
            )
          }
        }
      }

      item(key = "advanced") {
        SettingsSection(stringResource(StringsR.string.settings_section_advanced)) {
          SettingsGroup {
            SettingsToggle(
              icon = Icons.Outlined.Science,
              tint = Color(0xFF8A51DB),
              title = stringResource(StringsR.string.pref_experimental_playback_persistence),
              summary = stringResource(StringsR.string.experimental),
              checked = viewState.experimentalPlaybackPersistenceEnabled,
              onCheckedChange = listener::setExperimentalPlaybackPersistence,
              infoLabel = stringResource(StringsR.string.pref_experimental_playback_persistence_more_info),
              onInfo = listener::onExperimentalPlaybackPersistenceInfoClick,
            )
          }
        }
      }

      item(key = "about") {
        SettingsSection(stringResource(StringsR.string.settings_section_about)) {
          SettingsGroup {
            SettingsRow(
              icon = Icons.Outlined.Gavel,
              tint = Color(0xFF758091),
              title = stringResource(StringsR.string.open_source_licenses),
              modifier = Modifier.clickable { listener.openLicenses() },
              showChevron = true,
            )
            SettingsDivider()
            SettingsRow(
              icon = Icons.Outlined.CloudDownload,
              tint = Color(0xFF2485F5),
              title = stringResource(StringsR.string.update_check),
              summary = stringResource(if (offline) StringsR.string.offline_mode_blocked else StringsR.string.update_source),
              modifier = Modifier.clickable(enabled = !offline) { showUpdate = true },
              showChevron = !offline,
            )
            SettingsDivider()
            AppVersion(
              appVersion = viewState.appVersion,
              onClick = listener::onAppVersionClick,
            )
          }
        }
      }
    }
    Dialog(viewState, listener)
  }
  if (showUpdate) {
    UpdateSheet(viewState.appVersion) { showUpdate = false }
  }
  if (showAppearanceSettings) {
    AppearanceSettingsSheet(
      state = viewState,
      listener = listener,
      onDismiss = { showAppearanceSettings = false },
    )
  }
}

@ContributesTo(AppScope::class)
interface SettingsGraph {
  val settingsViewModel: SettingsViewModel
}

@ContributesTo(AppScope::class)
interface SettingsProvider {

  @Provides
  @IntoSet
  fun settingsNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.Settings> { key ->
    NavEntry(key) {
      Settings()
    }
  }
}

@Composable
fun Settings() {
  val viewModel = retain<SettingsViewModel> { rootGraphAs<SettingsGraph>().settingsViewModel }
  val snackbarHostState = remember { SnackbarHostState() }
  val viewState = viewModel.viewState()
  val currentResources = rememberUpdatedState(LocalResources.current)
  LaunchedEffect(viewModel) {
    viewModel.viewEffects.collect { viewEffect ->
      val resources = currentResources.value
      when (viewEffect) {
        is SettingsViewEffect.ScanFinished -> {
          val count = viewEffect.pendingBooks
          if (count == 0) {
            snackbarHostState.showSnackbar(resources.getString(StringsR.string.library_scan_no_candidates))
          } else {
            val result = snackbarHostState.showSnackbar(
              message = resources.getQuantityString(StringsR.plurals.library_scan_candidates, count, count),
              actionLabel = resources.getString(StringsR.string.library_scan_open_library),
              duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.reviewDiscoveries()
          }
        }
        SettingsViewEffect.ScanFailed -> snackbarHostState.showSnackbar(resources.getString(StringsR.string.library_scan_failed))
        SettingsViewEffect.DeveloperMenuUnlocked -> {
          snackbarHostState.showSnackbar(resources.getString(StringsR.string.developer_menu_unlocked))
        }
      }
    }
  }
  Settings(viewState, viewModel, snackbarHostState)
}

@Composable
private fun Dialog(
  viewState: SettingsViewState,
  listener: SettingsListener,
) {
  val dialog = viewState.dialog ?: return
  when (dialog) {
    SettingsViewState.Dialog.AutoRewindAmount -> {
      AutoRewindAmountDialog(
        currentSeconds = viewState.autoRewindInSeconds,
        onSecondsConfirm = listener::autoRewindAmountChang,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.SeekTime -> {
      SeekAmountDialog(
        currentSeconds = viewState.seekTimeInSeconds,
        onSecondsConfirm = listener::seekAmountChanged,
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.AutoSleepTimerDuration -> {
      AutoSleepTimerDurationDialog(
        initialDurationMinutes = viewState.autoSleepTimer.duration.inWholeMinutes.toInt(),
        onConfirm = { minutes ->
          listener.setAutoSleepTimerDuration(minutes)
          listener.dismissDialog()
        },
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.MediaButtonDoubleClickAction -> {
      MediaButtonActionDialog(
        title = stringResource(StringsR.string.pref_media_button_double_click),
        currentAction = viewState.mediaButtonDoubleClickAction,
        onActionConfirm = {
          listener.setMediaButtonDoubleClickAction(it)
          listener.dismissDialog()
        },
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.MediaButtonTripleAction -> {
      MediaButtonActionDialog(
        title = stringResource(StringsR.string.pref_media_button_triple_click),
        currentAction = viewState.mediaButtonTripleClickAction,
        onActionConfirm = {
          listener.setMediaButtonTripleClickAction(it)
          listener.dismissDialog()
        },
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.LockscreenSliderMode -> {
      LockscreenSliderDialog(
        currentMode = viewState.lockscreenSliderMode,
        onModeSelect = {
          listener.setLockscreenSliderMode(it)
          listener.dismissDialog()
        },
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.LockscreenSecondaryTextMode -> {
      LockscreenSecondaryTextDialog(
        currentMode = viewState.lockscreenSecondaryTextMode,
        onModeSelect = {
          listener.setLockscreenSecondaryTextMode(it)
          listener.dismissDialog()
        },
        onDismiss = listener::dismissDialog,
      )
    }
    SettingsViewState.Dialog.SleepTimerAutoResetInfo -> {
      GlassAlertDialog(
        onDismissRequest = listener::dismissDialog,
        title = { Text(stringResource(StringsR.string.pref_sleep_timer_auto_reset)) },
        text = { Text(stringResource(StringsR.string.pref_sleep_timer_auto_reset_info)) },
        confirmButton = {
          TextButton(onClick = listener::dismissDialog) {
            Text(stringResource(StringsR.string.close))
          }
        },
      )
    }
    SettingsViewState.Dialog.ExperimentalPlaybackPersistenceInfo -> {
      GlassAlertDialog(
        onDismissRequest = listener::dismissDialog,
        title = { Text(stringResource(StringsR.string.pref_experimental_playback_persistence)) },
        text = { Text(stringResource(StringsR.string.pref_experimental_playback_persistence_info)) },
        confirmButton = {
          TextButton(onClick = listener::dismissDialog) {
            Text(stringResource(StringsR.string.close))
          }
        },
      )
    }
    SettingsViewState.Dialog.IgnoreFileTagsInfo -> {
      GlassAlertDialog(
        onDismissRequest = listener::dismissDialog,
        title = { Text(stringResource(StringsR.string.pref_ignore_file_tags)) },
        text = { Text(stringResource(StringsR.string.pref_ignore_file_tags_info)) },
        confirmButton = {
          TextButton(onClick = listener::dismissDialog) {
            Text(stringResource(StringsR.string.close))
          }
        },
      )
    }
    is SettingsViewState.Dialog.IgnoreFileTagsConfirm -> {
      val sourceLabel = if (dialog.newValue) {
        stringResource(StringsR.string.file_tags)
      } else {
        stringResource(StringsR.string.folder_names)
      }
      GlassAlertDialog(
        onDismissRequest = listener::dismissDialog,
        title = { Text(stringResource(StringsR.string.ignore_file_tags_confirm_title)) },
        text = { Text(stringResource(StringsR.string.ignore_file_tags_confirm_message, sourceLabel)) },
        confirmButton = {
          Button(onClick = listener::confirmIgnoreFileTagsChange) {
            Text(stringResource(StringsR.string.rescan))
          }
        },
        dismissButton = {
          TextButton(onClick = listener::dismissDialog) {
            Text(stringResource(StringsR.string.dialog_cancel))
          }
        },
      )
    }
  }
}

@Composable
private fun LockscreenSliderRow(
  currentMode: LockscreenSliderMode,
  onClick: () -> Unit,
) {
  SettingsRow(
    icon = Icons.Outlined.Lock,
    tint = Color(0xFF3979E5),
    title = stringResource(StringsR.string.pref_lockscreen_slider),
    value = stringResource(currentMode.toLabelRes()),
    modifier = Modifier.clickable(onClick = onClick),
    showChevron = true,
  )
}

@Composable
private fun LockscreenSliderDialog(
  currentMode: LockscreenSliderMode,
  onModeSelect: (LockscreenSliderMode) -> Unit,
  onDismiss: () -> Unit,
) {
  GlassAlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(StringsR.string.pref_lockscreen_slider)) },
    text = {
      Column(Modifier.selectableGroup()) {
        LockscreenSliderMode.entries.forEach { mode ->
          SettingsChoice(
            label = stringResource(mode.toLabelRes()),
            selected = mode == currentMode,
            onClick = { onModeSelect(mode) },
          )
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(StringsR.string.close))
      }
    },
  )
}

@Composable
private fun LockscreenSecondaryTextRow(
  currentMode: LockscreenSecondaryTextMode,
  onClick: () -> Unit,
) {
  SettingsRow(
    icon = Icons.AutoMirrored.Outlined.ViewList,
    tint = Color(0xFF2793B4),
    title = stringResource(StringsR.string.pref_lockscreen_secondary_text),
    value = stringResource(currentMode.toLabelRes()),
    modifier = Modifier.clickable(onClick = onClick),
    showChevron = true,
  )
}

@Composable
private fun LockscreenSecondaryTextDialog(
  currentMode: LockscreenSecondaryTextMode,
  onModeSelect: (LockscreenSecondaryTextMode) -> Unit,
  onDismiss: () -> Unit,
) {
  GlassAlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(StringsR.string.pref_lockscreen_secondary_text)) },
    text = {
      Column(Modifier.selectableGroup()) {
        LockscreenSecondaryTextMode.entries.forEach { mode ->
          SettingsChoice(
            label = stringResource(mode.toLabelRes()),
            selected = mode == currentMode,
            onClick = { onModeSelect(mode) },
          )
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(StringsR.string.close))
      }
    },
  )
}

internal fun GridMode.toLabelRes(): Int = when (this) {
  GridMode.LIST -> StringsR.string.library_view_list
  GridMode.BOOKS -> StringsR.string.library_view_books
  GridMode.GRID, GridMode.FOLLOW_DEVICE -> StringsR.string.library_view_grid
}

private fun LockscreenSliderMode.toLabelRes(): Int = when (this) {
  LockscreenSliderMode.AUDIOBOOK -> StringsR.string.lockscreen_slider_audiobook
  LockscreenSliderMode.CHAPTER -> StringsR.string.lockscreen_slider_chapter
  LockscreenSliderMode.DISABLED -> StringsR.string.lockscreen_slider_disabled
}

private fun LockscreenSecondaryTextMode.toLabelRes(): Int = when (this) {
  LockscreenSecondaryTextMode.AUTHOR -> StringsR.string.lockscreen_secondary_text_author
  LockscreenSecondaryTextMode.CHAPTER -> StringsR.string.lockscreen_secondary_text_chapter
}
