package voice.features.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import voice.core.ui.glassCanvas
import voice.core.ui.glassSurface
import voice.core.strings.R as StringsR

@Composable
internal fun OnboardingPage(
  artwork: Int,
  title: String,
  subtitle: String,
  buttonText: String,
  onNext: () -> Unit,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
) {
  Column(
    modifier = modifier.fillMaxSize().glassCanvas().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (onBack != null) {
      IconButton(
        modifier = Modifier.align(Alignment.Start).glassSurface(CircleShape),
        onClick = onBack,
      ) {
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(StringsR.string.close))
      }
    }
    Column(
      modifier = Modifier
        .weight(1f)
        .widthIn(max = 440.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(vertical = 24.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (LocalWindowInfo.current.containerSize.height > with(LocalDensity.current) { 500.dp.toPx() }) {
        Image(
          painter = painterResource(artwork),
          contentDescription = null,
          modifier = if (artwork == R.drawable.welcome) {
            Modifier.size(148.dp).glassSurface(RoundedCornerShape(38.dp), base = Color(0xFF0D1A2F))
          } else {
            Modifier.size(228.dp, 180.dp)
          },
        )
      }
      Text(
        title,
        modifier = Modifier.padding(top = 32.dp),
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.Center,
      )
      Text(
        subtitle,
        modifier = Modifier.padding(top = 14.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
    Surface(
      onClick = onNext,
      modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().padding(bottom = 12.dp),
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
      Box(
        modifier = Modifier
          .heightIn(min = 56.dp)
          .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.11f), Color.Transparent)))
          .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(buttonText, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
      }
    }
  }
}
