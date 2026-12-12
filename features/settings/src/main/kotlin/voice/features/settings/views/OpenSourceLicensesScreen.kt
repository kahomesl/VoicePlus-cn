package voice.features.settings.views

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.util.withContext
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import voice.core.common.rootGraphAs
import voice.core.ui.GlassAlertDialog
import voice.core.ui.GlassTopAppBar
import voice.core.ui.libraryMist
import voice.navigation.Destination
import voice.navigation.NavEntryProvider
import voice.navigation.Navigator
import voice.core.strings.R as StringsR

@ContributesTo(AppScope::class)
interface OpenSourceLicensesGraph {
  val navigator: Navigator
}

@ContributesTo(AppScope::class)
interface OpenSourceLicensesProvider {
  @Provides
  @IntoSet
  fun openSourceLicensesNavEntryProvider(): NavEntryProvider<*> = NavEntryProvider<Destination.OpenSourceLicenses> { key ->
    NavEntry(key) {
      OpenSourceLicensesScreen()
    }
  }
}

@Composable
fun OpenSourceLicensesScreen() {
  val navigator = rootGraphAs<OpenSourceLicensesGraph>().navigator
  OpenSourceLicensesScreen(onClose = navigator::goBack)
}

@Composable
internal fun OpenSourceLicensesScreen(onClose: () -> Unit) {
  Scaffold(
    modifier = Modifier.libraryMist(),
    containerColor = Color.Transparent,
    topBar = {
      GlassTopAppBar(
        title = { Text(stringResource(StringsR.string.open_source_licenses)) },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
              contentDescription = stringResource(StringsR.string.close),
            )
          }
        },
      )
    },
  ) { paddingValues ->
    val context = LocalContext.current
    val metadata by produceState<Libs?>(null, context) {
      value = withContext(Dispatchers.IO) { Libs.Builder().withContext(context).build() }
    }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val libraries = metadata?.libraries.orEmpty()
    LazyColumn(
      modifier = Modifier.padding(horizontal = 16.dp),
      contentPadding = paddingValues,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(libraries, key = { it.uniqueId }) { library ->
        val authors = library.developers.mapNotNull { it.name }.joinToString(", ").ifBlank { library.organization?.name.orEmpty() }
        val licenses = library.licenses.joinToString { it.name }
        SettingsGroup {
          SettingsRow(
            icon = Icons.Outlined.Code,
            tint = Color(0xFF69748A),
            title = library.name,
            summary = listOf(authors, licenses, library.artifactVersion.orEmpty()).filter { it.isNotBlank() }.joinToString(" · "),
            modifier = Modifier.clickable(enabled = library.licenses.isNotEmpty()) { selectedId = library.uniqueId },
            showChevron = library.licenses.isNotEmpty(),
          )
        }
      }
    }
    libraries.find { it.uniqueId == selectedId }?.let { library ->
      GlassAlertDialog(
        onDismissRequest = { selectedId = null },
        title = { Text(library.name) },
        text = {
          Column {
            library.licenses.forEach { license ->
              Text(license.name, Modifier.padding(vertical = 8.dp))
              license.licenseContent?.takeIf { it.isNotBlank() }?.let { Text(it) }
              license.url?.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let { url ->
                Text(buildAnnotatedString { withLink(LinkAnnotation.Url(url)) { append(url) } })
              }
            }
          }
        },
        confirmButton = { TextButton(onClick = { selectedId = null }) { Text(stringResource(StringsR.string.close)) } },
      )
    }
  }
}
