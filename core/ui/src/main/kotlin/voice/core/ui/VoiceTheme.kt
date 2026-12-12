package voice.core.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
  val canvas = if (dark) Color(0xFF0C0D10) else Color(0xFFF3F4F8)
  val panel = if (dark) Color(0xFF1C1D22) else Color.White
  val ink = if (dark) Color(0xFFF6F6F9) else Color(0xFF17181C)
  MaterialTheme(
    colorScheme = accents.copy(
      surface = canvas,
      background = canvas,
      onBackground = ink,
      onSurface = ink,
      onSurfaceVariant = if (dark) Color(0xFFB3B4BE) else Color(0xFF60616A),
      outlineVariant = if (dark) Color(0xFF37383D) else Color(0xFFE1E2E8),
      surfaceContainerLowest = if (dark) Color(0xFF090A0D) else Color.White,
      surfaceContainerLow = panel,
      surfaceContainer = panel,
      surfaceContainerHigh = if (dark) Color(0xFF27282E) else Color.White,
      surfaceContainerHighest = if (dark) Color(0xFF36373F) else Color(0xFFE5E6EA),
    ),
    typography = VoiceTypography,
    shapes = VoiceShapes,
  ) {
    CompositionLocalProvider(LocalContentColor provides ink, content = content)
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
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.55).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.35).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = base.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.15).sp),
    bodyLarge = base.bodyLarge.copy(letterSpacing = 0.sp),
    bodyMedium = base.bodyMedium.copy(letterSpacing = 0.sp),
    labelLarge = base.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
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
