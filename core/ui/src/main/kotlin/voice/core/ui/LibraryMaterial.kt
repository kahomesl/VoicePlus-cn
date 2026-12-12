package voice.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** Brighten the selected accent, preserving the hue of custom palettes. */
@Composable
fun libraryAccent(): Color {
  val colors = MaterialTheme.colorScheme
  val dark = colors.surface.luminance() < .4f
  val primary = colors.primary
  val blue = if (dark) Color(0xFF75BEFF) else Color(0xFF0664D9)
  return if (primary.blue >= primary.green && primary.blue >= primary.red) {
    lerp(primary, blue, .85f)
  } else {
    primary
  }
}

@Composable
fun Modifier.libraryMist(canvasHeight: Int = 0): Modifier {
  val dark = MaterialTheme.colorScheme.surface.luminance() < .4f
  val accent = libraryAccent()
  val base = if (dark) Color(0xFF101116) else Color(0xFFF5F6F9)
  val ice = if (dark) Color(0xFF213739) else Color(0xFFC3E8E2)
  val iris = if (dark) Color(0xFF2A293F) else Color(0xFFD7D9EF)
  return background(base).drawWithCache {
    val height = maxOf(size.height, canvasHeight.toFloat())
    val span = maxOf(height, size.width, 1f)
    fun glow(
      color: Color,
      strength: Float,
      x: Float,
      y: Float,
      radius: Float,
    ) = Brush.radialGradient(
      colors = listOf(color.copy(alpha = strength), color.copy(alpha = 0f)),
      center = Offset(size.width * x, height * y),
      radius = span * radius,
    )
    val sky = glow(accent, if (dark) .11f else .08f, .13f, -.17f, .50f)
    val violet = glow(iris, .50f, 1.01f, .14f, .43f)
    val sea = glow(ice, .48f, -.05f, .29f, .36f)
    val reflected = glow(iris, .24f, .34f, 1.04f, .42f)
    onDrawBehind {
      drawRect(sky)
      drawRect(violet)
      drawRect(sea)
      drawRect(reflected)
    }
  }
}

@Composable
fun Modifier.libraryGlass(shape: Shape): Modifier {
  val dark = MaterialTheme.colorScheme.surface.luminance() < .4f
  val fill = if (dark) Color(0xBD24262E) else Color(0xC9FFFFFF)
  val edge = if (dark) .18f else .87f
  return shadow(
    elevation = 4.dp,
    shape = shape,
    clip = false,
    ambientColor = Color(0x1F253B52),
    spotColor = Color(0x1E24384C),
  ).clip(shape)
    .background(fill)
    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = if (dark) .04f else .26f), Color.Transparent)))
    .border(
      width = .65.dp,
      brush = Brush.linearGradient(
        listOf(
          Color.White.copy(alpha = edge),
          Color.White.copy(alpha = edge * .28f),
          Color.White.copy(
            alpha =
            edge * .67f,
          ),
        ),
      ),
      shape = shape,
    )
}

@Composable
fun Modifier.libraryAction(shape: Shape): Modifier {
  val accent = libraryAccent()
  val blue = accent.blue >= accent.green && accent.blue >= accent.red
  val tone = when {
    blue -> Color(0xFF1066D7)
    accent.luminance() > .22f -> lerp(accent, Color.Black, .43f)
    else -> accent
  }
  val high = if (blue) Color(0xFF1A78E6) else lerp(tone, Color.White, .10f)
  return shadow(
    elevation = 5.dp,
    shape = shape,
    clip = false,
    ambientColor = tone.copy(alpha = .24f),
    spotColor = tone.copy(alpha = .28f),
  ).clip(shape)
    .background(Brush.linearGradient(listOf(high, tone, lerp(tone, Color.Black, .035f))))
    .border(.8.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .55f), Color.Transparent)), shape)
}
