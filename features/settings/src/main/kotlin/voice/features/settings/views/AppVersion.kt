package voice.features.settings.views

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import voice.core.strings.R as StringsR

@Composable
internal fun AppVersion(
  appVersion: String,
  onClick: () -> Unit,
) {
  SettingsRow(
    icon = Icons.Outlined.Tag,
    tint = Color(0xFF69748A),
    title = stringResource(StringsR.string.pref_app_version),
    summary = stringResource(StringsR.string.pref_app_credit),
    value = appVersion,
    modifier = Modifier.clickable(onClick = onClick),
  )
}
