package voice.features.playbackScreen.view

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import voice.core.data.ChapterId
import voice.core.strings.R
import voice.core.ui.formatTime
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
import voice.features.playbackScreen.BookPlayViewState
import voice.features.playbackScreen.CaptionCue
import voice.features.playbackScreen.captionIndexAt
import voice.features.playbackScreen.captionMatches
import voice.features.playbackScreen.fileTime

@Composable
internal fun CaptionReader(
  track: CaptionTrack,
  state: BookPlayViewState,
  onClose: () -> Unit,
  onPlay: () -> Unit,
  onSeek: (ChapterId, Long, Long) -> Unit,
  onBookmark: suspend (ChapterId, Long, String) -> Boolean,
) {
  val document = track.document
  var settings by rememberSaveable(track.file.value) { mutableStateOf(false) }
  val showSource = settings || document?.cues.isNullOrEmpty()
  var requestedFile by rememberSaveable { mutableStateOf<String?>(null) }
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    // The app may have advanced to the next file while the system picker was open.
    if (uri != null && requestedFile == track.file.value) {
      track.reload(uri.toString())
      settings = false
    }
    requestedFile = null
  }
  val host = remember(track) { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val resources = LocalResources.current
  Dialog(
    onDismissRequest = onClose,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Box(
      Modifier.fillMaxSize().libraryMist().safeDrawingPadding().imePadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        Modifier.widthIn(max = 680.dp).fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          Modifier.fillMaxWidth().libraryGlass(RoundedCornerShape(26.dp)).padding(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.close)) }
          Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
              stringResource(R.string.caption_reader),
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              document?.captionName ?: state.title,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (!document?.cues.isNullOrEmpty()) {
            IconButton(onClick = { settings = !settings }) {
              Icon(Icons.Outlined.Tune, stringResource(R.string.caption_source), tint = libraryAccent())
            }
          }
        }
        if (showSource) {
          CaptionSource(
            track = track,
            onChoose = {
              requestedFile = track.file.value
              try {
                picker.launch(arrayOf("*/*"))
              } catch (_: android.content.ActivityNotFoundException) {
                track.selectionError = R.string.caption_unavailable
              }
            },
            onRead = { settings = false },
          )
        } else {
          key(track, document) {
            CaptionLines(
              cues = document.cues,
              offsetMs = track.binding.offsetMs,
              state = state,
              onPlay = onPlay,
              onJump = { time -> onSeek(track.file, state.markStartMs, time) },
              onSave = { time, text ->
                scope.launch {
                  val ok = onBookmark(track.file, time, text)
                  host.currentSnackbarData?.dismiss()
                  host.showSnackbar(resources.getString(if (ok) R.string.bookmark_added else R.string.bookmark_unavailable))
                }
              },
            )
          }
        }
      }
      SnackbarHost(host, Modifier.align(Alignment.BottomCenter))
    }
    val error = track.selectionError
    LaunchedEffect(track, error) {
      if (error != null) {
        host.showSnackbar(resources.getString(error))
        track.selectionError = null
      }
    }
  }
}

@Composable
private fun CaptionLines(
  cues: List<CaptionCue>,
  offsetMs: Long,
  state: BookPlayViewState,
  onPlay: () -> Unit,
  onJump: (Long) -> Unit,
  onSave: (Long, String) -> Unit,
) {
  val accent = libraryAccent()
  val focus = LocalFocusManager.current
  val active = cues.captionIndexAt(state.filePositionMs, offsetMs)
  var query by rememberSaveable { mutableStateOf("") }
  var following by rememberSaveable { mutableStateOf(true) }
  val filter = query.trim()
  val matches by key(filter) {
    produceState<List<Int>?>(null) {
      value = withContext(Dispatchers.Default) { cues.captionMatches(filter) }
    }
  }
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    ReaderSearch(query, stringResource(R.string.caption_search), onChange = { query = it })
    val list = rememberLazyListState()
    val dragging by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragging) {
      if (dragging) following = false
    }
    val indices = matches
    // Hearing the next line must not reset the user's search results or a manual scroll.
    val anchor = when {
      filter.isNotEmpty() || !following -> null
      active >= 0 -> active
      else -> {
        val match = cues.binarySearchBy(state.filePositionMs - offsetMs) { it.startMs }
        if (match >= 0) match else -match - 1
      }
    }
    LaunchedEffect(indices, filter) {
      if (indices != null && filter.isNotEmpty() && indices.isNotEmpty()) list.scrollToItem(0)
    }
    LaunchedEffect(indices, anchor) {
      if (indices == null || indices.isEmpty()) return@LaunchedEffect
      if (anchor != null) {
        val match = indices.binarySearch(anchor)
        val row = if (match >= 0) match else (-match - 1).coerceAtMost(indices.lastIndex)
        val offset = -list.layoutInfo.viewportSize.height / 4
        if (list.layoutInfo.visibleItemsInfo.any { it.index == row }) {
          list.animateScrollToItem(row, offset)
        } else {
          list.scrollToItem(row, offset)
        }
      }
    }
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      state = list,
      contentPadding = PaddingValues(vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      if (indices != null && indices.isEmpty()) {
        item { Text(stringResource(R.string.caption_no_results), Modifier.padding(16.dp)) }
      }
      items(indices.orEmpty(), key = { it }) { index ->
        val cue = cues[index]
        val position = cue.fileTime(offsetMs)
        val enabled = position < state.fileDurationMs
        val current = index == active
        val shape = RoundedCornerShape(20.dp)
        Column(
          Modifier.fillMaxWidth()
            .then(if (current) Modifier.libraryGlass(shape).background(accent.copy(alpha = .08f)) else Modifier)
            .clip(shape)
            .combinedClickable(
              enabled = enabled,
              onClickLabel = stringResource(R.string.caption_jump),
              onLongClickLabel = stringResource(R.string.bookmark_add_named),
              onLongClick = { onSave(position, cue.text) },
              onClick = {
                focus.clearFocus()
                onJump(position)
                query = ""
                following = true
              },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          Text(
            if (enabled) formatTime(position) else stringResource(R.string.caption_outside),
            style = MaterialTheme.typography.labelMedium,
            color = if (current) accent else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            cue.text,
            style = MaterialTheme.typography.titleMedium,
            color = if (current) accent else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
          )
        }
      }
    }
    Row(
      Modifier.fillMaxWidth().libraryGlass(RoundedCornerShape(32.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      FullscreenPlayButton(playing = state.playing, backdrop = null, onClick = onPlay, size = 48.dp)
      Text(formatTime(state.filePositionMs), style = MaterialTheme.typography.labelLarge)
      TextButton(onClick = {
        focus.clearFocus()
        query = ""
        following = true
      }) {
        Text(stringResource(R.string.caption_follow))
      }
    }
  }
}
