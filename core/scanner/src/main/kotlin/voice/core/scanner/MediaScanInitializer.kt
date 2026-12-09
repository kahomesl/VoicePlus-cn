package voice.core.scanner

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import voice.core.initializer.AppInitializer

@ContributesIntoSet(AppScope::class)
public class MediaScanInitializer(private val mediaScanTrigger: MediaScanTrigger) : AppInitializer {

  override fun onAppStart(application: android.app.Application) {
    mediaScanTrigger.scan()
    mediaScanTrigger.scanOnFolderChanges()
    // A file can be copied during even a brief trip to the file manager. Refresh on a real
    // return from the background; navigation within the app keeps its separate entry cooldown.
    application.registerActivityLifecycleCallbacks(
      ScanOnReturnToForeground { mediaScanTrigger.scan(restartIfScanning = true) },
    )
  }
}
