package voice.core.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.WeakHashMap

/** Device-local preference, independent of a library import. Only the listener can opt back in. */
public object OfflineMode {
  private val status = MutableStateFlow(false)
  private val clients = WeakHashMap<Dispatcher, Unit>()
  public val enabled: StateFlow<Boolean> = status.asStateFlow()

  public fun initialize(context: Context) {
    update(context.getSharedPreferences("network_policy", Context.MODE_PRIVATE).getBoolean("offline", false))
  }

  public fun set(
    context: Context,
    offline: Boolean,
  ) {
    update(offline)
    context.getSharedPreferences("network_policy", Context.MODE_PRIVATE).edit { putBoolean("offline", offline) }
  }

  private fun update(offline: Boolean) {
    status.value = offline
    if (offline) synchronized(clients) { clients.keys.toList() }.forEach { it.cancelAll() }
  }

  internal fun register(dispatcher: Dispatcher) {
    synchronized(clients) { clients[dispatcher] = Unit }
  }
}

/** Run before DNS, connection setup or retries. Also cancel downloads already in flight. */
public fun OkHttpClient.Builder.guardOffline(): OkHttpClient.Builder {
  val dispatcher = Dispatcher()
  OfflineMode.register(dispatcher)
  return dispatcher(dispatcher).addInterceptor { chain ->
    if (OfflineMode.enabled.value) throw IOException("Offline mode")
    chain.proceed(chain.request())
  }
}
