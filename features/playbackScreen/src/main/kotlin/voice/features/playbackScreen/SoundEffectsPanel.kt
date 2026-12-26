package voice.features.playbackScreen

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import voice.core.data.BookId
import voice.core.playback.audio.SoundEffectStore
import voice.core.playback.audio.SoundPreset
import voice.core.playback.audio.SoundProfile
import voice.core.playback.audio.bandFrequencies
import voice.core.ui.GlassSheet
import voice.core.ui.GlassSwitch
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass
import voice.features.playbackScreen.view.PlayerSlider
import kotlin.math.roundToInt
import voice.core.strings.R as StringsR

@Composable
internal fun SoundEffectsPanel(
  book: BookId,
  fallback: Float,
  store: SoundEffectStore,
  dismiss: () -> Unit,
) {
  DisposableEffect(store, book) {
    onDispose { store.flush() }
  }
  LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { store.flush() }
  val revision by store.revision.collectAsState()
  val profile = remember(book, fallback, revision) { store.profile(book, fallback) }
  fun edit(change: (SoundProfile) -> SoundProfile) {
    store.save(book, change(store.profile(book, fallback)))
  }
  fun preview(change: (SoundProfile) -> SoundProfile) {
    val previous = store.profile(book, fallback)
    val updated = change(previous)
    if (updated != previous) store.preview(book, updated)
  }
  val colors = MaterialTheme.colorScheme
  val accent = libraryAccent()
  GlassSheet(onDismissRequest = dismiss) { close ->
    Row(
      Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        stringResource(StringsR.string.sound_effects),
        Modifier.weight(1f).semantics { heading() },
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      TextButton(onClick = { store.save(book, SoundProfile()) }) {
        Text(stringResource(StringsR.string.sound_reset), color = accent)
      }
      IconButton(onClick = close) {
        Icon(
          Icons.Outlined.Close,
          stringResource(StringsR.string.close),
          Modifier.libraryGlass(CircleShape).padding(8.dp).size(20.dp),
        )
      }
    }
    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp).padding(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      val group = RoundedCornerShape(24.dp)
      val divider = colors.onSurface.copy(alpha = .10f)
      Column(Modifier.fillMaxWidth().libraryGlass(group).padding(horizontal = 16.dp, vertical = 3.dp)) {
        SwitchRow(stringResource(StringsR.string.sound_enabled), profile.enabled) { on -> edit { it.copy(enabled = on) } }
        HorizontalDivider(thickness = .5.dp, color = divider)
        SwitchRow(stringResource(StringsR.string.sound_per_book), store.independent(book)) { on ->
          store.setIndependent(book, on, fallback)
        }
      }
      PresetPicker(profile.preset, profile.enabled) { preset -> edit { it.copy(preset = preset) } }
      Column(Modifier.fillMaxWidth().libraryGlass(group).padding(horizontal = 16.dp, vertical = 6.dp)) {
        val boost = stringResource(StringsR.string.volume_boost)
        val numberStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(boost, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
          Text("+${profile.boost} dB", style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = accent)
        }
        PlayerSlider(
          value = profile.boost,
          valueRange = 0f..18f,
          steps = 35,
          accent = accent,
          onValueChange = { value -> preview { it.copy(boost = (value * 2).roundToInt() / 2f) } },
          onValueChangeFinished = store::flush,
          modifier = Modifier.semantics { contentDescription = boost },
        )
        HorizontalDivider(thickness = .5.dp, color = divider)
        bandFrequencies.forEachIndexed { index, hz ->
          val label = if (hz < 1000) "$hz Hz" else "${hz / 1000} kHz"
          val gain = profile.bands[index]
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, Modifier.width(52.dp), style = numberStyle)
            PlayerSlider(
              value = gain.toFloat(),
              valueRange = -12f..12f,
              steps = 23,
              enabled = profile.canEditBands,
              accent = accent,
              onValueChange = { value -> preview { it.withBand(index, value.roundToInt()) } },
              onValueChangeFinished = store::flush,
              modifier = Modifier.weight(1f).semantics { contentDescription = label },
            )
            Text(
              (if (gain > 0) "+" else "") + "$gain dB",
              Modifier.width(56.dp),
              textAlign = TextAlign.End,
              style = numberStyle,
              color = if (profile.canEditBands) accent else colors.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SwitchRow(
  label: String,
  checked: Boolean,
  change: (Boolean) -> Unit,
) {
  val press = remember { MutableInteractionSource() }
  Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
      value = checked,
      role = Role.Switch,
      onValueChange = change,
      interactionSource = press,
      indication = LocalIndication.current,
    ),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, Modifier.weight(1f))
    GlassSwitch(checked, onCheckedChange = null, interactionSource = press)
  }
}

@Composable
private fun PresetPicker(
  current: SoundPreset,
  enabled: Boolean,
  onSelect: (SoundPreset) -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  val accent = libraryAccent()
  val shape = RoundedCornerShape(22.dp)
  Column(
    Modifier.libraryGlass(shape).padding(5.dp).selectableGroup(),
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    SoundPreset.entries.chunked(3).forEach { presets ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        presets.forEach { preset ->
          val selected = current == preset
          val tint by animateColorAsState(
            if (selected) accent.copy(alpha = if (enabled) .14f else .06f) else Color.Transparent,
            label = "preset",
          )
          Box(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(17.dp))
              .background(tint)
              .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(preset) })
              .padding(4.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              stringResource(preset.label),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              textAlign = TextAlign.Center,
              color = when {
                !enabled -> colors.onSurface.copy(alpha = 0.5f)
                selected -> accent
                else -> colors.onSurfaceVariant
              },
            )
          }
        }
      }
    }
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
