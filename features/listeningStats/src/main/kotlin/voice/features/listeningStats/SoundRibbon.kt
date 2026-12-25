package voice.features.listeningStats

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import voice.core.ui.libraryAccent

/** A static highlight on the trailing edge. The actual time series lives in ListeningTrend. */
@Composable
internal fun Modifier.soundRibbon(): Modifier {
  val accent = libraryAccent()
  val sea = lerp(accent, Color(0xFF23E4CF), .75f)
  val iris = lerp(accent, Color(0xFF9377FF), .74f)
  return drawWithCache {
    val w = size.width
    val h = size.height
    fun x(u: Float) = w * if (layoutDirection == LayoutDirection.Rtl) 1f - u else u
    val contours = mutableListOf<Pair<Path, Brush>>()
    val films = mutableListOf<Pair<Path, Brush>>()
    fun layer(
      start: Color,
      finish: Color,
      curve: Path.(Float, Boolean) -> Unit,
    ) {
      val paint = Brush.linearGradient(
        0f to start.copy(alpha = 0f),
        .32f to start.copy(alpha = .01f),
        .64f to start.copy(alpha = .36f),
        1f to finish.copy(alpha = .65f),
        start = Offset(x(.38f), 0f),
        end = Offset(x(1f), 0f),
      )
      val film = Path().apply {
        curve(0f, false)
        curve(1f, true)
        close()
      }
      films += film to paint
      repeat(15) { i ->
        contours += Path().apply { curve(i / 14f, false) } to paint
      }
    }
    fun Path.band(
      t: Float,
      reverse: Boolean,
      start: Float,
      a: Float,
      b: Float,
      end: Float,
    ) {
      if (reverse) {
        lineTo(x(1.04f), h * end)
        cubicTo(x(.83f), h * b, x(.62f + t * .06f), h * a, x(.38f), h * start)
      } else {
        moveTo(x(.38f), h * start)
        cubicTo(x(.62f + t * .06f), h * a, x(.83f), h * b, x(1.04f), h * end)
      }
    }
    layer(iris, accent) { t, reverse ->
      band(t, reverse, .79f + .11f * t, .29f + .07f * t, 1.28f - .32f * t, .65f - .41f * t)
    }
    layer(accent, sea) { t, reverse ->
      band(t, reverse, .71f + .12f * t, 1.24f - .16f * t, -.40f + .28f * t, .34f + .41f * t)
    }
    layer(sea, iris) { t, reverse ->
      band(t, reverse, .83f + .10f * t, 1.11f - .25f * t, .02f + .47f * t, .76f - .61f * t)
    }
    val glow = Brush.radialGradient(
      listOf(sea.copy(alpha = .21f), sea.copy(alpha = 0f)),
      center = Offset(x(.83f), h * .51f),
      radius = h * .48f,
    )
    val style = Stroke(width = .64.dp.toPx())
    onDrawBehind {
      drawRect(glow)
      films.forEach { (path, brush) -> drawPath(path, brush, alpha = .45f) }
      contours.forEach { (path, brush) -> drawPath(path, brush, style = style) }
    }
  }
}
