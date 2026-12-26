package voice.app.di

import android.app.Application
import android.app.LocaleManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import androidx.appcompat.app.AppLocalesMetadataHolderService
import dev.zacsweers.metro.HasMemberInjections
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.runBlocking
import voice.core.common.rootGraph
import voice.core.data.InterruptedSessionFinalizer
import voice.core.data.store.snapshot.LibrarySnapshotService
import voice.core.initializer.AppInitializer

@HasMemberInjections
open class App : Application() {

  @Inject
  lateinit var appInitializers: Set<AppInitializer>

  @Inject
  lateinit var librarySnapshotService: LibrarySnapshotService

  @Inject
  lateinit var interruptedSessionFinalizer: InterruptedSessionFinalizer

  override fun onCreate() {
    super.onCreate()
    voice.core.data.OfflineMode.initialize(this)
    preserveSystemLanguage()

    rootGraph = createGraph()
      .also { graph ->
        graph.inject(this)
      }

    runBlocking {
      // Finalize a session the dead process couldn't close, then restore-if-wiped. Both run before
      // the snapshot writer starts observing, so neither races a fresh snapshot write.
      interruptedSessionFinalizer.finalizeIfNeeded()
      librarySnapshotService.restoreIfNeeded()
    }
    librarySnapshotService.start()

    appInitializers.forEach {
      it.onAppStart(this)
    }
  }

  // AppCompat 1.8 can see an empty locale list before the first Activity attaches.
  // Mark its one-time migration complete only if Android already has a language override.
  private fun preserveSystemLanguage() {
    if (Build.VERSION.SDK_INT < 33 || getSystemService(LocaleManager::class.java)?.applicationLocales?.isEmpty != false) return

    val marker = ComponentName(this, AppLocalesMetadataHolderService::class.java)
    if (packageManager.getComponentEnabledSetting(marker) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
      packageManager.setComponentEnabledSetting(marker, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
    }
  }

  open fun createGraph(): AppGraph {
    return createGraphFactory<ProductionAppGraph.Factory>().create(this)
  }
}
