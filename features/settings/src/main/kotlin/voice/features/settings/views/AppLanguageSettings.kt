package voice.features.settings.views

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import voice.core.ui.GlassSheet
import voice.core.strings.R as StringsR

private enum class AppLanguage(
  val tag: String,
  val label: Int,
) {
  SYSTEM("", StringsR.string.app_language_system),
  CHINESE("zh-CN", StringsR.string.app_language_chinese),
  ENGLISH("en-US", StringsR.string.app_language_english),
}

@Composable
internal fun AppLanguageSettings() {
  var open by rememberSaveable { mutableStateOf(false) }
  var locales by remember { mutableStateOf(AppCompatDelegate.getApplicationLocales()) }
  // System settings can change the override without changing the effective locale.
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    locales = AppCompatDelegate.getApplicationLocales()
  }
  val locale = if (locales.isEmpty) null else locales[0]
  val selected = when (val tag = locale?.toLanguageTag().orEmpty()) {
    "zh-Hans-CN", "zh-Hans" -> AppLanguage.CHINESE
    else -> AppLanguage.entries.find { it.tag == tag }
  }
  SettingsRow(
    icon = Icons.Outlined.Language,
    tint = Color(0xFF2485F5),
    title = stringResource(StringsR.string.app_language),
    value = if (selected != null) stringResource(selected.label) else locale?.getDisplayName(locale),
    modifier = Modifier.clickable { open = true },
    showChevron = true,
  )
  if (open) {
    GlassSheet(
      onDismissRequest = { open = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        Modifier
          .verticalScroll(rememberScrollState())
          .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = stringResource(StringsR.string.app_language),
            modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
          TextButton(onClick = { open = false }) {
            Text(stringResource(StringsR.string.app_language_done))
          }
        }
        SettingsGroup {
          Column(Modifier.selectableGroup().padding(6.dp)) {
            AppLanguage.entries.forEach { option ->
              SettingsChoice(
                label = stringResource(option.label),
                selected = option == selected,
                onClick = {
                  if (option != selected) {
                    val target = LocaleListCompat.forLanguageTags(option.tag)
                    locales = target
                    AppCompatDelegate.setApplicationLocales(target)
                  }
                },
              )
            }
          }
        }
        Text(
          text = stringResource(StringsR.string.app_language_hint),
          modifier = Modifier.padding(horizontal = 6.dp),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
