package voice.features.listeningStats

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import java.time.format.DateTimeFormatter
import voice.core.strings.R as StringsR

@Composable
internal fun ListeningTrend(
  state: ListeningStatsViewState,
  stacked: Boolean,
) {
  val locale = LocalConfiguration.current.locales[0]
  val accent = libraryAccent()
  val colors = MaterialTheme.colorScheme
  val periods = listOf(StringsR.string.stats_seven_days, StringsR.string.stats_thirty_days, StringsR.string.stats_twelve_months)
  var range by rememberSaveable { mutableIntStateOf(0) }
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val monthly = range == 2
  val points = when (range) {
    0 -> state.dailyData.takeLast(7)
    1 -> state.dailyData
    else -> state.monthlyData
  }
  if (points.isEmpty()) return
  var selection by rememberSaveable(range) { mutableIntStateOf(points.lastIndex) }
  val selected = selection.coerceIn(points.indices)
  val dates = remember(range, locale, state.asOf, points.size) {
    val skeleton = if (monthly) "yMMM" else "MMMdEEE"
    val formatter = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    points.indices.map { i ->
      val back = (points.lastIndex - i).toLong()
      if (monthly) state.asOf.minusMonths(back) else state.asOf.minusDays(back)
    }.map { it.format(formatter) }
  }
  Column(
    Modifier.fillMaxWidth().libraryGlass(RoundedCornerShape(26.dp)).padding(start = 17.dp, end = 17.dp, top = 12.dp, bottom = 15.dp),
  ) {
    FlowRow(
      Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        stringResource(StringsR.string.stats_trend),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = if (stacked) Modifier.fillMaxWidth() else Modifier.align(Alignment.CenterVertically),
      )
      Row(
        Modifier.align(
          Alignment.CenterVertically,
        ).selectableGroup().background(colors.onSurface.copy(alpha = .064f), CircleShape).padding(3.dp),
      ) {
        periods.forEachIndexed { index, title ->
          val active = index == range
          val bg by animateColorAsState(if (active) colors.surfaceContainerLow else Color.Transparent, label = "Period")
          Box(
            Modifier
              .shadow(if (active) 2.dp else 0.dp, CircleShape)
              .background(bg, CircleShape)
              .selectable(active, role = Role.Tab) { range = index }
              .heightIn(min = 30.dp)
              .padding(horizontal = if (stacked) 9.dp else 11.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              stringResource(title),
              style = MaterialTheme.typography.labelMedium,
              color = if (active) accent else colors.onSurfaceVariant,
            )
          }
        }
      }
    }
    Row(
      Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(formatDuration(points[selected].valueMs), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Text(dates[selected], style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
    val peak = points.maxOf { it.valueMs }.coerceAtLeast(1L)
    val guides = colors.onSurface.copy(alpha = .11f)
    val fill = lerp(accent, Color(0xFF52CCFF), .40f)
    val gradient = Brush.verticalGradient(listOf(fill, accent))
    val quiet = Brush.verticalGradient(listOf(fill.copy(alpha = .35f), accent.copy(alpha = .45f)))
    Row(
      Modifier
        .fillMaxWidth()
        .height(102.dp)
        .drawBehind {
          val dots = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
          repeat(4) { row ->
            val y = size.height * row / 3f
            drawLine(guides, Offset(0f, y), Offset(size.width, y), .8.dp.toPx(), pathEffect = dots)
          }
        }
        .pointerInput(points.size, rtl) {
          detectHorizontalDragGestures { change, _ ->
            val x = change.position.x / size.width
            val fraction = if (rtl) 1f - x else x
            selection = (fraction * points.size).toInt().coerceIn(points.indices)
          }
        },
    ) {
      points.forEachIndexed { i, point ->
        val active = i == selected
        val label = stringResource(StringsR.string.listening_stats_selected_period, dates[i], formatDuration(point.valueMs))
        val fraction by animateFloatAsState((point.valueMs.toFloat() / peak).coerceIn(.04f, 1f), label = "Listening time")
        Box(
          Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .selectable(active, role = Role.Button) { selection = i }
            .semantics { contentDescription = label },
          contentAlignment = Alignment.BottomCenter,
        ) {
          if (point.valueMs == 0L) {
            Box(Modifier.size(5.dp).background(if (active) accent else colors.outlineVariant, CircleShape))
          } else {
            Box(
              Modifier
                .fillMaxWidth(if (range == 0) .48f else .65f)
                .fillMaxHeight(fraction)
                .background(if (active) gradient else quiet, RoundedCornerShape(6.dp)),
            )
          }
        }
      }
    }
    Row(Modifier.fillMaxWidth().padding(top = 9.dp).clearAndSetSemantics {}) {
      val labels = when (range) {
        0 -> points.map { it.label }
        1 -> (0 until 6).map { state.asOf.minusDays((27 - it * 5).toLong()).dayOfMonth.toString() }
        else -> points.indices.map { state.asOf.minusMonths((points.lastIndex - it).toLong()).monthValue.toString() }
      }
      labels.forEachIndexed { index, label ->
        val active = selected == if (range == 1) index * 5 + 2 else index
        Text(
          label,
          modifier = Modifier.weight(1f),
          textAlign = TextAlign.Center,
          color = if (active) accent else colors.onSurfaceVariant,
          fontSize = 12.sp,
          fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
          maxLines = 1,
        )
      }
    }
  }
}
