package voice.core.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.core.DataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import voice.core.common.rootGraphAs
import voice.core.data.ThemeColor

@Composable
fun VoiceTheme(content: @Composable () -> Unit) {
  val dark = isDarkTheme()
  val accents = voiceColorScheme(themeSetting(ThemeColor.DYNAMIC) { themeColorStore }, dark)
  val canvas = if (dark) Color(0xFF111216) else Color(0xFFF3F4F8)
  val panel = if (dark) Color(0xFF222329) else Color.White
  MaterialTheme(
    colorScheme = accents.copy(
      surface = canvas,
      background = canvas,
      surfaceContainerLowest = if (dark) Color(0xFF090A0D) else Color.White,
      surfaceContainerLow = panel,
      surfaceContainer = panel,
      surfaceContainerHigh = if (dark) Color(0xFF2C2D34) else Color(0xFFFAFAFC),
      surfaceContainerHighest = if (dark) Color(0xFF36373F) else Color(0xFFE5E6EA),
    ),
    typography = VoiceTypography,
    shapes = VoiceShapes,
  ) {
    content()
  }
}

private val VoiceShapes = Shapes(
  extraSmall = RoundedCornerShape(9.dp),
  small = RoundedCornerShape(14.dp),
  medium = RoundedCornerShape(18.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(30.dp),
)

private val VoiceTypography = Typography().let { base ->
  base.copy(
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
  )
}

/** Previews have no graph, so they render the defaults. */
@Composable
internal fun <T> themeSetting(
  default: T,
  store: SharedGraph.() -> DataStore<T>,
): T {
  if (LocalInspectionMode.current) return default
  val flow = remember { rootGraphAs<SharedGraph>().store().data }
  // UIAppStartInitializer has loaded these stores, so this returns from memory without a default-coloured frame.
  val initial = remember { runBlocking { flow.first() } }
  return flow.collectAsState(initial = initial, context = Dispatchers.Unconfined).value
}
