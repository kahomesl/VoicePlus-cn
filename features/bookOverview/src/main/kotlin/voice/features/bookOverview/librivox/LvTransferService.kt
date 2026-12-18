package voice.features.bookOverview.librivox

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import voice.core.strings.R as StringsR

internal class LvTransferService : Service() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var worker: Job? = null
  private var latestStartId = 0
  private var lastNotification = 0L

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    LvTransfers.initialize(this)
    getSystemService(NotificationManager::class.java).createNotificationChannel(
      NotificationChannel(CHANNEL, getString(StringsR.string.lv_transfer_channel), NotificationManager.IMPORTANCE_LOW),
    )
  }

  override fun onStartCommand(
    intent: Intent?,
    flags: Int,
    startId: Int,
  ): Int {
    latestStartId = startId
    if (worker?.isActive != true) {
      try {
        startForeground(NOTIFICATION, notification(null))
      } catch (_: RuntimeException) {
        LvTransfers.pauseAll()
        stopSelfResult(startId)
        return START_NOT_STICKY
      }
      worker = scope.launch {
        try {
          LvTransfers.drain(::publishProgress)
        } finally {
          // A new start may already be queued by Android, even before its onStartCommand arrives.
          if (stopSelfResult(latestStartId)) stopForeground(STOP_FOREGROUND_REMOVE)
        }
      }
    }
    return START_NOT_STICKY
  }

  override fun onTimeout(
    startId: Int,
    fgsType: Int,
  ) {
    LvTransfers.pauseAll()
    scope.cancel()
    stopSelf()
  }

  override fun onDestroy() {
    if (worker?.isActive == true) LvTransfers.pauseAll()
    scope.cancel()
    super.onDestroy()
  }

  private fun publishProgress(job: LvJob) {
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
      return
    }
    val now = SystemClock.elapsedRealtime()
    if (now - lastNotification < 800) return
    lastNotification = now
    getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification(job))
  }

  private fun notification(job: LvJob?): Notification {
    val builder = Notification.Builder(this, CHANNEL)
      .setSmallIcon(android.R.drawable.stat_sys_download)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setContentTitle(job?.book?.title ?: getString(StringsR.string.lv_transfer_channel))
      .setProgress(100, job?.percent ?: 0, job == null)
    if (job != null) builder.setContentText(getString(StringsR.string.lv_transfer_progress, job.percent))
    packageManager.getLaunchIntentForPackage(packageName)?.let {
      builder.setContentIntent(PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE))
    }
    return builder.build()
  }

  private companion object {
    const val CHANNEL = "librivox_downloads"
    const val NOTIFICATION = 13401
  }
}
