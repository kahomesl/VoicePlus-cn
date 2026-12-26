package voice.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.shouldBe
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class OfflineModeTest {
  private val context = ApplicationProvider.getApplicationContext<Context>()

  @After fun reset() {
    OfflineMode.set(context, false)
  }

  @Test fun blocksExistingClientsBeforeDnsAndRemembersChoice() {
    var attempts = 0
    val client = OkHttpClient.Builder().guardOffline().addInterceptor {
      attempts++
      throw IOException("No transport")
    }.build()
    val request = Request.Builder().url("https://example.invalid/test").build()
    OfflineMode.set(context, true)
    OfflineMode.initialize(context)
    OfflineMode.enabled.value shouldBe true
    runCatching { client.newCall(request).execute().close() }.isFailure shouldBe true
    attempts shouldBe 0
    OfflineMode.set(context, false)
    runCatching { client.newCall(request).execute().close() }.isFailure shouldBe true
    attempts shouldBe 1
  }
}
