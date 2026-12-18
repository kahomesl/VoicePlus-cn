package voice.features.settings.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal fun updateFile(context: Context): File = File(context.cacheDir, "app-updates/update.apk")

// A release checksum protects the transfer. Only the installed app's signing identity
// can authorize an upgrade, even if a different APK were uploaded to the repository.
internal fun sameAppUpgrade(
  installed: PackageInfo,
  archive: PackageInfo,
  expectedVersion: String,
): Boolean {
  val signers = installed.signingInfo?.apkContentsSigners.orEmpty().toSet()
  return installed.packageName == archive.packageName &&
    installed.longVersionCode < archive.longVersionCode &&
    archive.versionName == expectedVersion &&
    GithubReleases.newer(expectedVersion, installed.versionName.orEmpty()) &&
    signers.isNotEmpty() && signers == archive.signingInfo?.apkContentsSigners?.toSet()
}

@Suppress("DEPRECATION")
internal suspend fun installerIntent(
  context: Context,
  release: ReleaseApk,
): Intent = withContext(Dispatchers.IO) {
  val file = updateFile(context)
  val pm = context.packageManager
  val current = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
  val next = pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
  if (next == null || !sameAppUpgrade(current, next, release.version)) {
    file.delete()
    throw IllegalArgumentException("APK identity or version mismatch")
  }
  val uri = FileProvider.getUriForFile(context, "${context.packageName}.coverprovider", file)
  Intent(Intent.ACTION_VIEW)
    .setDataAndType(uri, "application/vnd.android.package-archive")
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
