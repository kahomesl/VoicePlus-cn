package voice.features.settings.views

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import voice.core.ui.GlassTopAppBar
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
    topBar = {
      GlassTopAppBar(
        title = { Text(stringResource(StringsR.string.open_source_licenses)) },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(
              imageVector = Icons.Outlined.Close,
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
    LazyColumn(contentPadding = paddingValues) {
      items(libraries, key = { it.uniqueId }) { library ->
        val authors = library.developers.mapNotNull { it.name }.joinToString(", ").ifBlank { library.organization?.name.orEmpty() }
        ListItem(
          modifier = Modifier.clickable(enabled = library.licenses.isNotEmpty()) { selectedId = library.uniqueId },
          headlineContent = { Text(library.name) },
          supportingContent = {
            Text(listOf(authors, library.licenses.joinToString { it.name }).filter { it.isNotBlank() }.joinToString("\n"))
          },
          trailingContent = { library.artifactVersion?.let { Text(it) } },
        )
      }
    }
    libraries.find { it.uniqueId == selectedId }?.let { library ->
      AlertDialog(
        onDismissRequest = { selectedId = null },
        title = { Text(library.name) },
        text = {
          Column(Modifier.verticalScroll(rememberScrollState())) {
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
