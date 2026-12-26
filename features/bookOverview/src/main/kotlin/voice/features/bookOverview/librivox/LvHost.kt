package voice.features.bookOverview.librivox

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import voice.core.common.rootGraphAs
import voice.core.data.BookId
import voice.core.data.OfflineMode
import voice.core.ui.GeneratedCover
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.core.ui.libraryMist
import voice.navigation.Destination
import voice.navigation.NavEntryProvider
import voice.core.strings.R as StringsR

@ContributesTo(AppScope::class)
interface LvDownloadsProvider {
  @Provides
  @IntoSet
  fun downloadsNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.LibriVoxDownloads> { key ->
    NavEntry(key) {
      LvHost(query = null)
    }
  }
}

@Composable
internal fun LvTabs(
  online: Boolean,
  onSwitch: (Boolean) -> Unit,
) {
  val focus = LocalFocusManager.current
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
    horizontalArrangement = Arrangement.spacedBy(9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(Modifier.weight(1f).libraryGlass(CircleShape).padding(4.dp)) {
      for (source in listOf(false, true)) {
        val selected = source == online
        val glass = if (selected) Modifier.libraryGlass(CircleShape) else Modifier
        Box(
          Modifier.weight(1f).then(glass).clickable {
            focus.clearFocus()
            onSwitch(source)
          }.padding(vertical = 10.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            if (source) "LibriVox" else stringResource(StringsR.string.lv_library),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) libraryAccent() else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    IconButton(
      modifier = Modifier.libraryGlass(CircleShape),
      onClick = {
        focus.clearFocus()
        rootGraphAs<LvGraph>().lvNavigator.goTo(Destination.LibriVoxDownloads)
      },
    ) {
      Icon(Icons.Outlined.FileDownload, stringResource(StringsR.string.lv_downloads), tint = libraryAccent())
    }
  }
}

@Composable
internal fun LvHost(query: String?) {
  val context = LocalContext.current
  val graph = rootGraphAs<LvGraph>()
  val importer = graph.lvImporter
  val jobs by LvTransfers.jobs.collectAsStateWithLifecycle()
  val active by importer.active.collectAsStateWithLifecycle()
  val result by importer.result.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()
  var confirm by rememberSaveable { mutableStateOf<Int?>(null) }
  var discard by rememberSaveable { mutableStateOf<Int?>(null) }
  var picking by rememberSaveable { mutableStateOf<Int?>(null) }
  var detail by rememberSaveable { mutableStateOf<Int?>(null) }
  var source by remember { mutableStateOf<List<LvBook>?>(null) }
  val recent by LvCatalog.recent.collectAsStateWithLifecycle()
  val books = remember(source, recent) {
    if (recent.isEmpty()) return@remember source
    source?.map { book ->
      recent[book.id]?.let { chapters -> book.copy(chapters = chapters, count = chapters.size) } ?: book
    }
  }
  var failed by remember { mutableStateOf(false) }
  var version by remember { mutableIntStateOf(0) }
  val chooseFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
    val job = picking?.let(jobs::get)
    picking = null
    if (tree != null && job != null) importer.add(job, tree)
  }
  val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
  LaunchedEffect(Unit) { LvTransfers.initialize(context) }
  LaunchedEffect(result) {
    result?.let {
      Toast.makeText(context, it, Toast.LENGTH_LONG).show()
      importer.result.compareAndSet(it, null)
    }
  }
  LaunchedEffect(version, query == null) {
    if (query != null) {
      failed = false
      try {
        source = LvCatalog.read(context.applicationContext)
      } catch (error: CancellationException) {
        throw error
      } catch (_: Exception) {
        failed = true
      }
    }
  }

  fun action(book: LvBook) {
    val job = jobs[book.id]
    when (job?.state) {
      null, LvState.PAUSED, LvState.ERROR -> {
        if (OfflineMode.enabled.value) {
          Toast.makeText(context, StringsR.string.offline_mode_blocked, Toast.LENGTH_SHORT).show()
          return
        }
        if (Build.VERSION.SDK_INT >= 33 && jobs.isEmpty() &&
          context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
          notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        LvTransfers.start(context, book)
      }
      LvState.DOWNLOADING -> LvTransfers.pause(book.id)
      LvState.READY -> if (active == null) {
        confirm = book.id
      } else {
        Toast.makeText(context, StringsR.string.lv_pending, Toast.LENGTH_SHORT).show()
      }
      LvState.IMPORTED -> scope.launch {
        if (importer.exists(job)) {
          detail = null
          graph.lvNavigator.goTo(Destination.Playback(BookId(job.uri)))
        } else {
          Toast.makeText(context, StringsR.string.lv_missing, Toast.LENGTH_LONG).show()
        }
      }
    }
  }

  if (query == null) {
    LvQueue(
      jobs = jobs.values.toList().asReversed(),
      active = active,
      onClose = graph.lvNavigator::goBack,
      onBook = { detail = it.id },
      onAction = ::action,
      onDiscard = { discard = it },
    )
  } else {
    val list = books
    when {
      list != null -> LvBrowse(list, query, jobs, { detail = it.id }, ::action)
      failed -> TextButton(onClick = { version++ }) { Text(stringResource(StringsR.string.lv_fail)) }
      else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    }
  }
  detail?.let { id ->
    val selected = remember(id, books, jobs[id]?.key) { books?.find { it.id == id } ?: jobs[id]?.book }
    if (selected != null) LvDetails(selected, jobs[id], ::action) { detail = null }
  }
  confirm?.let(jobs::get)?.let { job ->
    val folder = importer.destination()
    fun choose() {
      picking = job.book.id
      confirm = null
      chooseFolder.launch(folder)
    }
    AlertDialog(
      onDismissRequest = { confirm = null },
      shape = RoundedCornerShape(30.dp),
      title = { Text(stringResource(StringsR.string.lv_confirm)) },
      text = {
        Column {
          Text(stringResource(StringsR.string.lv_explain, job.book.title, job.book.chapters.size))
          if (folder != null) {
            Text(
              stringResource(StringsR.string.lv_dest, DocumentsContract.getTreeDocumentId(folder)),
              Modifier.padding(top = 12.dp),
              fontWeight = FontWeight.SemiBold,
            )
            TextButton(onClick = ::choose) { Text(stringResource(StringsR.string.lv_change)) }
          }
        }
      },
      dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(StringsR.string.lv_cancel)) } },
      confirmButton = {
        TextButton(
          onClick = {
            if (folder == null) {
              choose()
            } else {
              confirm = null
              importer.add(job, folder)
            }
          },
        ) {
          Text(stringResource(if (folder == null) StringsR.string.lv_folder else StringsR.string.lv_confirm))
        }
      },
    )
  }
  discard?.let(jobs::get)?.let { job ->
    val label = if (job.state == LvState.IMPORTED) StringsR.string.lv_hide else StringsR.string.lv_remove
    AlertDialog(
      onDismissRequest = { discard = null },
      title = { Text(stringResource(label)) },
      text = { Text(stringResource(StringsR.string.lv_remove_text)) },
      dismissButton = { TextButton(onClick = { discard = null }) { Text(stringResource(StringsR.string.lv_cancel)) } },
      confirmButton = {
        TextButton(
          onClick = {
            if (active != job.book.id) LvTransfers.cancel(job.book.id)
            discard = null
          },
        ) { Text(stringResource(label)) }
      },
    )
  }
}

@Composable
private fun LvQueue(
  jobs: List<LvJob>,
  active: Int?,
  onClose: () -> Unit,
  onBook: (LvBook) -> Unit,
  onAction: (LvBook) -> Unit,
  onDiscard: (Int) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val resources = LocalResources.current
  var updating by remember { mutableStateOf(false) }
  val offline by OfflineMode.enabled.collectAsStateWithLifecycle()
  Column(Modifier.fillMaxSize().libraryMist().safeDrawingPadding().padding(horizontal = 16.dp)) {
    Row(
      Modifier.fillMaxWidth().padding(vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      IconButton(onClick = onClose, modifier = Modifier.libraryGlass(CircleShape)) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(StringsR.string.lv_back))
      }
      Text(stringResource(StringsR.string.lv_downloads), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      item {
        Row(
          Modifier.fillMaxWidth().libraryGlass(RoundedCornerShape(24.dp)).padding(horizontal = 16.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("LibriVox · " + stringResource(StringsR.string.lv_catalog), Modifier.weight(1f))
          if (offline) {
            Text(stringResource(StringsR.string.offline_mode_title), style = MaterialTheme.typography.labelLarge)
          } else if (updating) {
            CircularProgressIndicator(Modifier.size(24.dp))
          } else {
            TextButton(
              onClick = {
                updating = true
                scope.launch {
                  val text = try {
                    val added = LvCatalog.refresh(context.applicationContext)
                    resources.getString(StringsR.string.lv_updated, added)
                  } catch (error: CancellationException) {
                    throw error
                  } catch (_: Exception) {
                    resources.getString(StringsR.string.lv_network)
                  } finally {
                    updating = false
                  }
                  Toast.makeText(context, text, Toast.LENGTH_LONG).show()
                }
              },
            ) { Text(stringResource(StringsR.string.lv_update)) }
          }
        }
      }
      if (jobs.isEmpty()) {
        item {
          Column(Modifier.padding(horizontal = 16.dp, vertical = 25.dp)) {
            Text(stringResource(StringsR.string.lv_empty), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(StringsR.string.lv_hint), Modifier.padding(top = 6.dp))
          }
        }
      }
      items(jobs, key = { it.book.id }) { job ->
        val busy = active == job.book.id
        Row(
          Modifier.fillMaxWidth().libraryGlass(RoundedCornerShape(23.dp)).padding(start = 12.dp, end = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            Modifier.weight(1f).clickable { onBook(job.book) }.padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            GeneratedCover(name = job.book.title, modifier = Modifier.size(width = 48.dp, height = 60.dp))
            Column(Modifier.padding(start = 12.dp)) {
              Text(job.book.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
              Text(
                if (busy) stringResource(StringsR.string.lv_adding) else lvActionLabel(job),
                style = MaterialTheme.typography.bodySmall,
                color = libraryAccent(),
              )
              if (job.error != 0) Text(stringResource(job.error), style = MaterialTheme.typography.bodySmall)
            }
          }
          IconButton(onClick = { onAction(job.book) }, enabled = !busy) {
            Icon(lvActionIcon(job), lvActionLabel(job), tint = libraryAccent())
          }
          IconButton(onClick = { onDiscard(job.book.id) }, enabled = !busy) {
            Icon(
              Icons.Outlined.Close,
              stringResource(
                if (job.state ==
                  LvState.IMPORTED
                ) {
                  StringsR.string.lv_hide
                } else {
                  StringsR.string.lv_remove
                },
              ),
            )
          }
        }
      }
    }
  }
}
