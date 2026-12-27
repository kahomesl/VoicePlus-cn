package voice.features.settings.views

import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import kotlinx.coroutines.CancellationException
import voice.core.ui.GlassSheet
import voice.features.settings.update.GithubReleases
import voice.features.settings.update.ReleaseApk
import voice.features.settings.update.TransferProgress
import voice.features.settings.update.TransferStage
import voice.features.settings.update.UpdateDownloadException
import voice.features.settings.update.UpdateFailure
import voice.features.settings.update.installerIntent
import voice.features.settings.update.updateFile
import voice.core.strings.R as StringsR

private enum class UpdateStep { CHECKING, CURRENT, AVAILABLE, DOWNLOADING, PERMISSION, CHECK_FAILED, FAILED, INSTALL_FAILED }

@Composable
internal fun UpdateSheet(
  installed: String,
  dismiss: () -> Unit,
) {
  val onDismiss by rememberUpdatedState(dismiss)
  val context = LocalContext.current
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  var step by remember { mutableStateOf(UpdateStep.CHECKING) }
  var release by remember { mutableStateOf<ReleaseApk?>(null) }
  var transfer by remember { mutableStateOf<TransferProgress?>(null) }
  var failure by remember { mutableStateOf<UpdateFailure?>(null) }
  val preview = context.packageName.endsWith(".debug")
  val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
    step = if (context.packageManager.canRequestPackageInstalls()) UpdateStep.DOWNLOADING else UpdateStep.PERMISSION
  }

  // This sheet only exists after a tap. Dismissing it cancels any in-flight check or transfer.
  LaunchedEffect(step) {
    var verified = false
    try {
      when (step) {
        UpdateStep.CHECKING -> {
          val latest = GithubReleases.latest()
          release = latest
          step = if (GithubReleases.newer(latest.version, installed)) UpdateStep.AVAILABLE else UpdateStep.CURRENT
        }
        UpdateStep.DOWNLOADING -> {
          val latest = checkNotNull(release)
          transfer = null
          GithubReleases.download(latest, updateFile(context)) { transfer = it }
          verified = true
          val intent = installerIntent(context, latest)
          lifecycle.withResumed {
            context.startActivity(intent)
            onDismiss()
          }
        }
        else -> Unit
      }
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (error: Exception) {
      failure = (error as? UpdateDownloadException)?.reason
      step = when {
        step == UpdateStep.CHECKING -> UpdateStep.CHECK_FAILED
        verified -> UpdateStep.INSTALL_FAILED
        else -> UpdateStep.FAILED
      }
    }
  }

  val version = release?.version.orEmpty()
  val progress = transfer
  val percent = progress?.percent ?: 0
  val text = when (step) {
    UpdateStep.CHECKING -> stringResource(StringsR.string.update_checking)
    UpdateStep.CURRENT -> stringResource(StringsR.string.update_current, installed, version)
    UpdateStep.AVAILABLE -> stringResource(StringsR.string.update_available, installed, version)
    UpdateStep.DOWNLOADING -> when (progress?.stage) {
      TransferStage.PRIMARY, null -> stringResource(StringsR.string.update_downloading, percent)
      TransferStage.FALLBACK -> stringResource(StringsR.string.update_fallback, percent)
      TransferStage.RETRY -> stringResource(StringsR.string.update_retrying, percent)
      TransferStage.VERIFYING -> stringResource(StringsR.string.update_verifying)
    }
    UpdateStep.CHECK_FAILED -> stringResource(StringsR.string.update_check_failed)
    UpdateStep.FAILED -> stringResource(
      when (failure) {
        UpdateFailure.NETWORK -> StringsR.string.update_network_failure
        UpdateFailure.STORAGE -> StringsR.string.update_storage_failure
        UpdateFailure.INTEGRITY -> StringsR.string.update_integrity_failure
        null -> StringsR.string.update_failed
      },
    )
    UpdateStep.INSTALL_FAILED -> stringResource(StringsR.string.update_install_failed)
    UpdateStep.PERMISSION -> stringResource(StringsR.string.update_permission)
  }
  val busy = step == UpdateStep.CHECKING || step == UpdateStep.DOWNLOADING
  GlassSheet(
    onDismissRequest = dismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          stringResource(StringsR.string.update_check),
          modifier = Modifier.weight(1f).semantics { heading() },
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        TextButton(onClick = dismiss) {
          Text(stringResource(if (busy) android.R.string.cancel else StringsR.string.app_language_done))
        }
      }
      Text(text, style = MaterialTheme.typography.bodyLarge)
      when {
        step == UpdateStep.CHECKING -> LinearProgressIndicator(Modifier.fillMaxWidth())
        step == UpdateStep.DOWNLOADING -> {
          LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
          TransferDetails(progress, checkNotNull(release).size)
        }
        step == UpdateStep.CHECK_FAILED -> Button(onClick = { step = UpdateStep.CHECKING }) {
          Text(stringResource(StringsR.string.update_retry))
        }
        preview -> Text(
          stringResource(StringsR.string.update_test),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        step != UpdateStep.CURRENT -> {
          Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
              try {
                if (context.packageManager.canRequestPackageInstalls()) {
                  step = UpdateStep.DOWNLOADING
                } else {
                  permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()))
                }
              } catch (_: RuntimeException) {
                step = UpdateStep.PERMISSION
              }
            },
          ) {
            Text(stringResource(if (step == UpdateStep.FAILED) StringsR.string.update_retry else StringsR.string.update_install))
          }
        }
      }
    }
  }
}

@Composable
private fun TransferDetails(
  progress: TransferProgress?,
  size: Long,
) {
  val context = LocalContext.current
  val amount = stringResource(
    StringsR.string.update_amount,
    Formatter.formatFileSize(context, progress?.bytes ?: 0L),
    Formatter.formatFileSize(context, size),
  )
  val active = progress?.takeUnless { it.stage == TransferStage.VERIFYING }
  val speed = active?.bytesPerSecond?.takeIf { it > 0 }?.let {
    stringResource(StringsR.string.update_speed, Formatter.formatShortFileSize(context, it))
  }
  val eta = active?.remainingSeconds?.takeIf { it > 0 }?.let {
    stringResource(StringsR.string.update_eta, DateUtils.formatElapsedTime(it))
  }
  Text(
    text = listOfNotNull(amount, speed, eta).joinToString(" · "),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}
