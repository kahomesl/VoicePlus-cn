package voice.core.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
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
      colors = listOf(accent.copy(alpha = 0.31f), Color.Transparent),
      center = Offset(size.width * 0.98f, size.height * 0.12f),
      radius = size.maxDimension.coerceAtLeast(1f) * 0.82f,
    )
    val reflection = Brush.radialGradient(
      colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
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
): Modifier {
  val dark = base.luminance() < 0.4f
  val opacity = when {
    backdrop == null -> 0.91f
    dark -> 0.55f
    else -> 0.58f
  }
  val tint = base.copy(alpha = opacity)
  val optics = if (backdrop == null) {
    Modifier
  } else {
    Modifier.drawBackdrop(
      backdrop = backdrop,
      shape = { shape },
      effects = {
        blur(8.dp.toPx())
        lens(9.dp.toPx(), 14.dp.toPx())
      },
      shadow = null,
      highlight = null,
    )
  }
  return shadow(
    elevation = 5.dp,
    shape = shape,
    clip = false,
    ambientColor = Color.Black.copy(alpha = 0.22f),
    spotColor = Color.Black.copy(alpha = 0.25f),
  )
    .clip(shape)
    .then(optics)
    .background(tint)
    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = if (dark) 0.09f else 0.32f), Color.Transparent)))
    .border(
      width = 1.dp,
      brush = Brush.linearGradient(
        listOf(Color.White.copy(alpha = if (dark) 0.42f else 0.9f), base.copy(alpha = 0.15f), Color.White.copy(alpha = 0.32f)),
      ),
      shape = shape,
    )
}

@Composable
fun GlassTopAppBar(
  title: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  navigationIcon: @Composable () -> Unit = {},
  actions: @Composable RowScope.() -> Unit = {},
  scrollBehavior: TopAppBarScrollBehavior? = null,
  backdrop: LayerBackdrop? = null,
) {
  TopAppBar(
    title = title,
    navigationIcon = navigationIcon,
    actions = actions,
    modifier = modifier
      .windowInsetsPadding(TopAppBarDefaults.windowInsets)
      .padding(horizontal = 12.dp, vertical = 5.dp)
      .glassSurface(RoundedCornerShape(28.dp), backdrop),
    windowInsets = WindowInsets(0, 0, 0, 0),
    expandedHeight = 54.dp,
    scrollBehavior = scrollBehavior,
    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
  )
}
