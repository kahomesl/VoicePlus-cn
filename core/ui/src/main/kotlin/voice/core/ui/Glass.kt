package voice.core.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens

/** Older devices draw the tinted material without recording a second graphics layer. */
@Composable
fun rememberGlassBackdrop(): LayerBackdrop? =
  if (Build.VERSION.SDK_INT >= 31) rememberLayerBackdrop() else null

fun Modifier.glassSource(backdrop: LayerBackdrop?): Modifier =
  if (backdrop == null) this else layerBackdrop(backdrop)

@Composable
fun Modifier.glassCanvas(accent: Color = MaterialTheme.colorScheme.primary): Modifier {
  val base = MaterialTheme.colorScheme.surface
  return background(base).drawWithCache {
    val wash = Brush.radialGradient(
      colors = listOf(accent.copy(alpha = 0.10f), Color.Transparent),
      center = Offset(size.width * 0.98f, size.height * 0.12f),
      radius = size.maxDimension.coerceAtLeast(1f) * 0.82f,
    )
    val reflection = Brush.radialGradient(
      colors = listOf(accent.copy(alpha = 0.055f), Color.Transparent),
      center = Offset(size.width * 0.05f, size.height * 0.9f),
      radius = size.maxDimension.coerceAtLeast(1f) * 0.65f,
    )
    onDrawBehind {
      drawRect(wash)
      drawRect(reflection)
    }
  }
}

@Composable
fun Modifier.glassSurface(
  shape: Shape,
  backdrop: LayerBackdrop? = null,
  base: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
  transmission: Float? = null,
): Modifier {
  val dark = base.luminance() < 0.4f
  val opacity = when {
    backdrop == null -> 0.975f
    transmission != null -> 1f - transmission.coerceIn(0f, 1f)
    dark -> 0.63f
    else -> 0.68f
  }
  val tint = base.copy(alpha = opacity)
  val optics = if (backdrop == null) {
    Modifier
  } else {
    Modifier.drawBackdrop(
      backdrop = backdrop,
      shape = { shape },
      effects = {
        blur(14.dp.toPx())
        lens(8.dp.toPx(), 12.dp.toPx())
      },
      shadow = null,
      highlight = null,
    )
  }
  return shadow(
    elevation = 7.dp,
    shape = shape,
    clip = false,
    ambientColor = Color.Black.copy(alpha = 0.14f),
    spotColor = Color.Black.copy(alpha = 0.16f),
  )
    .clip(shape)
    .then(optics)
    .background(tint)
    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = if (dark) 0.065f else 0.24f), Color.Transparent)))
    .border(
      width = 0.8.dp,
      brush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = if (dark) 0.34f else 0.98f), base.copy(alpha = 0.12f), Color.White.copy(alpha = 0.26f)),
      ),
      shape = shape,
    )
}

@Composable
fun GlassTopAppBar(
  title: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  navigationIcon: (@Composable () -> Unit)? = null,
  actions: (@Composable RowScope.() -> Unit)? = null,
  scrollBehavior: TopAppBarScrollBehavior? = null,
  backdrop: LayerBackdrop? = null,
) {
  CenterAlignedTopAppBar(
    title = { ProvideTextStyle(MaterialTheme.typography.titleMedium, title) },
    navigationIcon = {
      if (navigationIcon != null) {
        Box(Modifier.glassSurface(CircleShape, backdrop), contentAlignment = Alignment.Center) { navigationIcon() }
      }
    },
    actions = {
      if (actions != null) {
        Row(Modifier.glassSurface(CircleShape, backdrop), verticalAlignment = Alignment.CenterVertically, content = actions)
      }
    },
    modifier = modifier
      .windowInsetsPadding(TopAppBarDefaults.windowInsets)
      .padding(horizontal = 10.dp, vertical = 4.dp),
    windowInsets = WindowInsets(0, 0, 0, 0),
    expandedHeight = 56.dp,
    scrollBehavior = scrollBehavior,
    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
  )
}
