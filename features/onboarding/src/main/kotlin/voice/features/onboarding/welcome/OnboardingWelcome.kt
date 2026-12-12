package voice.features.onboarding.welcome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import voice.core.common.rootGraphAs
import voice.core.ui.VoiceTheme
import voice.features.onboarding.OnboardingPage
import voice.features.onboarding.R
import voice.core.strings.R as StringsR

@Composable
fun OnboardingWelcome(modifier: Modifier = Modifier) {
  val viewModel = retain<OnboardingWelcomeViewModel> {
    rootGraphAs<OnboardingWelcomeProvider>()
      .onboardingWelcomeViewModel
  }
  OnboardingWelcome(modifier = modifier, onNext = viewModel::next)
}

@Composable
private fun OnboardingWelcome(
  onNext: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OnboardingPage(
    modifier = modifier,
    artwork = R.drawable.welcome,
    title = stringResource(StringsR.string.onboarding_welcome_title),
    subtitle = stringResource(StringsR.string.onboarding_welcome_subtitle),
    buttonText = stringResource(StringsR.string.onboarding_button_next),
    onNext = onNext,
  )
}

@Composable
@Preview
private fun OnboardingWelcomePreview() {
  VoiceTheme {
    OnboardingWelcome(
      onNext = {},
    )
  }
}
