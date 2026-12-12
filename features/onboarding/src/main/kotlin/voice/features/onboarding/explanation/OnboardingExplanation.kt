package voice.features.onboarding.explanation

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
fun OnboardingExplanation(modifier: Modifier = Modifier) {
  val viewModel = retain<OnboardingExplanationViewModel> {
    rootGraphAs<OnboardingExplanationProvider>()
      .onboardingExplanationViewModel
  }
  OnboardingExplanation(
    modifier = modifier,
    onClose = viewModel::onClose,
    onContinue = viewModel::onContinue,
  )
}

@Composable
fun OnboardingExplanation(
  onClose: () -> Unit,
  onContinue: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OnboardingPage(
    modifier = modifier,
    artwork = R.drawable.bookshelf_artwork,
    title = stringResource(StringsR.string.onboarding_explanation_title),
    subtitle = stringResource(StringsR.string.onboarding_explanation_subtitle),
    buttonText = stringResource(StringsR.string.onboarding_button_next),
    onNext = onContinue,
    onBack = onClose,
  )
}

@Composable
@Preview
private fun OnboardingExplanationPreview() {
  VoiceTheme {
    OnboardingExplanation(
      onClose = {},
      onContinue = {},
    )
  }
}
