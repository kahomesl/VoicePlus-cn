package voice.features.playbackScreen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import voice.core.data.BookId
import voice.core.playback.audio.SoundEffectStore
import voice.core.playback.audio.SoundPreset
import voice.core.playback.audio.SoundProfile
import voice.core.playback.audio.bandFrequencies
import voice.core.ui.glassSurface
import kotlin.math.roundToInt
import voice.core.strings.R as StringsR

@Composable
internal fun SoundEffectsPanel(book: BookId, fallback: Float, store: SoundEffectStore, dismiss: () -> Unit) {
  val revision by store.revision.collectAsState()
  val profile = remember(book, fallback, revision) { store.profile(book, fallback) }
  fun edit(change: (SoundProfile) -> SoundProfile) {
    store.save(book, change(store.profile(book, fallback)))
  }
  Dialog(onDismissRequest = dismiss) {
    Column(
      Modifier.fillMaxWidth().glassSurface(MaterialTheme.shapes.extraLarge).padding(16.dp),
    ) {
      Text(stringResource(StringsR.string.sound_effects), style = MaterialTheme.typography.headlineSmall)
      Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        SwitchRow(stringResource(StringsR.string.sound_enabled), profile.enabled) { on -> edit { it.copy(enabled = on) } }
        SwitchRow(stringResource(StringsR.string.sound_per_book), store.independent(book)) { on ->
          store.setIndependent(book, on, fallback)
        }
        Row(
          Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SoundPreset.entries.forEach { preset ->
            FilterChip(
              selected = profile.preset == preset,
              enabled = profile.enabled,
              onClick = { edit { it.copy(preset = preset) } },
              label = { Text(stringResource(preset.label)) },
            )
          }
        }
        val boost = stringResource(StringsR.string.volume_boost)
        Text("$boost  +${profile.boost} dB", style = MaterialTheme.typography.titleSmall)
        Slider(
          value = profile.boost, valueRange = 0f..18f, steps = 35, enabled = profile.enabled,
          onValueChange = { value -> edit { it.copy(boost = (value * 2).roundToInt() / 2f) } },
          modifier = Modifier.semantics { contentDescription = boost },
        )
        bandFrequencies.forEachIndexed { index, hz ->
          val label = if (hz < 1000) "$hz Hz" else "${hz / 1000} kHz"
          val gain = profile.bands[index]
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, Modifier.width(52.dp), style = MaterialTheme.typography.labelMedium)
            Slider(
              value = gain.toFloat(), valueRange = -12f..12f, steps = 23, enabled = profile.enabled,
              onValueChange = { value -> edit { it.withBand(index, value.roundToInt()) } },
              modifier = Modifier.weight(1f).semantics { contentDescription = label },
            )
            Text((if (gain > 0) "+" else "") + "$gain dB", Modifier.width(43.dp), style = MaterialTheme.typography.labelMedium)
          }
        }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = { store.save(book, SoundProfile()) }) { Text(stringResource(StringsR.string.sound_reset)) }
        TextButton(onClick = dismiss) { Text(stringResource(StringsR.string.close)) }
      }
    }
  }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, change: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = change),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, Modifier.weight(1f))
    Switch(checked, onCheckedChange = null)
  }
}

private val SoundPreset.label: Int get() = when (this) {
  SoundPreset.Flat -> StringsR.string.sound_flat
  SoundPreset.Vocal -> StringsR.string.sound_vocal
  SoundPreset.Treble -> StringsR.string.sound_treble
  SoundPreset.BassCut -> StringsR.string.sound_bass_cut
  SoundPreset.DeEsser -> StringsR.string.sound_de_esser
  SoundPreset.Custom -> StringsR.string.sound_custom
}
