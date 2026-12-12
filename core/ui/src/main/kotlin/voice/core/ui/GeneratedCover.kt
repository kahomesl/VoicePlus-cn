package voice.core.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

private val coverInks = listOf(
  Color(0xFF164963),
  Color(0xFF6E3846),
  Color(0xFF363964),
  Color(0xFF23514C),
  Color(0xFF4C3A60),
  Color(0xFF6D4439),
)

fun generatedCoverColor(name: String): Color = coverInks[name.hashCode().ushr(1) % coverInks.size]

/** Local cover artwork. The adjacent book label supplies the accessible title and author. */
@Composable
fun GeneratedCover(
  name: String,
  modifier: Modifier = Modifier,
  author: String? = null,
) {
  val measurer = rememberTextMeasurer()
  val ink = generatedCoverColor(name)
  val seed = name.hashCode()
  Spacer(
    modifier.clipToBounds().drawWithCache {
      val w = size.width
      val h = size.height
      val unit = size.minDimension
      val small = unit < 80.dp.toPx()
      val paper = Color(0xFFFFF6E3)
      val sun = if (seed and 1 == 0) Color(0xFFFFCE86) else paper
      val sky = Brush.verticalGradient(
        0f to lerp(ink, Color.Black, .24f),
        .35f to ink,
        .76f to lerp(ink, sun, .74f),
        1f to ink,
      )
      val x = if (seed and 4 == 0) .71f else .31f
      val horizon = if (small) .54f else .64f
      val disc = Offset(w * x, h * horizon)
      val radius = unit * (.10f + seed.ushr(8).and(7) * .008f)
      val depth = lerp(ink, Color.Black, .50f)
      val ridges = List(4) { i ->
        val y = horizon + .04f + i * .072f
        val sway = if (seed.ushr(i + 4) and 1 == 0) .14f else -.14f
        Path().apply {
          moveTo(0f, h * (y - sway * .42f))
          cubicTo(w * .31f, h * (y + sway), w * .66f, h * (y - sway), w, h * (y + sway * .54f))
          lineTo(w, h)
          lineTo(0f, h)
          close()
        } to lerp(lerp(ink, paper, .46f), depth, i / 3f)
      }
      val inset = .095f * unit
      val available = Constraints(maxWidth = (w - inset * 2).toInt().coerceAtLeast(1))
      val title = if (small) {
        null
      } else {
        measurer.measure(
          text = name,
          style = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            fontSize = (unit * if (name.length > 10) .116f else .147f).toSp(),
            color = paper,
          ),
          constraints = available,
          overflow = TextOverflow.Ellipsis,
          maxLines = 2,
        )
      }
      val byline = if (small || author.isNullOrBlank()) {
        null
      } else {
        measurer.measure(
          text = author,
          style = TextStyle(fontSize = (unit * .066f).toSp(), color = paper.copy(alpha = .84f)),
          constraints = available,
          overflow = TextOverflow.Ellipsis,
          maxLines = 1,
        )
      }
      onDrawBehind {
        drawRect(sky)
        drawCircle(sun, radius, disc)
        for ((ridge, color) in ridges) drawPath(ridge, color)
        if (title != null) {
          drawText(title, topLeft = Offset(inset, inset))
          val ruleY = inset + title.size.height + unit * .048f
          drawLine(paper.copy(alpha = .70f), Offset(inset, ruleY), Offset(inset + unit * .17f, ruleY), unit * .006f)
          if (byline != null) drawText(byline, topLeft = Offset(inset, ruleY + unit * .045f))
        }
      }
    },
  )
}
