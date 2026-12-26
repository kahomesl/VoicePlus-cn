package voice.features.playbackScreen.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import voice.core.strings.R
import voice.core.ui.libraryAccent
import voice.core.ui.libraryGlass

@Composable
internal fun CaptionSource(
  track: CaptionTrack,
  onChoose: () -> Unit,
  onRead: () -> Unit,
) {
  val document = track.document
  val binding = track.binding
  val card = Modifier.fillMaxWidth().libraryGlass(RoundedCornerShape(24.dp)).padding(16.dp)
  val label = MaterialTheme.typography.labelLarge
  val accent = libraryAccent()
  Column(
    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(card, verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(stringResource(R.string.caption_audio), color = accent, style = label)
      Text(document?.audioName.orEmpty())
      Text(
        stringResource(if (binding.uri == null) R.string.caption_automatic else R.string.caption_manual),
        color = accent,
        style = label,
      )
      document?.captionName?.let { Text(it) }
      if (document == null) {
        Text(stringResource(R.string.caption_loading))
      } else {
        document.error?.let { Text(stringResource(it)) }
      }
      TextButton(onClick = onChoose, enabled = document != null) {
        Text(stringResource(R.string.caption_choose), fontWeight = FontWeight.Bold)
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = { track.reload() }, enabled = document != null) { Text(stringResource(R.string.caption_reload)) }
        TextButton(onClick = track::restoreAutomatic, enabled = binding.uri != null || binding.offsetMs != 0L) {
          Text(stringResource(R.string.caption_restore))
        }
      }
    }
    if (document != null && document.cues.isNotEmpty()) {
      Column(card, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.caption_offset_hint), style = MaterialTheme.typography.bodySmall)
        var raw by remember(binding) { mutableStateOf(binding.offsetMs.toString()) }
        val offset = raw.toLongOrNull()?.takeIf { it in -86_400_000L..86_400_000L }
        OutlinedTextField(
          modifier = Modifier.fillMaxWidth(),
          value = raw,
          onValueChange = { raw = it },
          singleLine = true,
          isError = offset == null,
          label = { Text(stringResource(R.string.caption_offset)) },
          shape = RoundedCornerShape(16.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          TextButton(onClick = { raw = ((offset ?: 0L) - 100).coerceAtLeast(-86_400_000L).toString() }) { Text("−100") }
          TextButton(onClick = { raw = "0" }) { Text(stringResource(R.string.caption_zero)) }
          TextButton(onClick = { raw = ((offset ?: 0L) + 100).coerceAtMost(86_400_000L).toString() }) { Text("+100") }
        }
        Text(stringResource(R.string.caption_gestures), color = accent, style = label)
        val preview = remember(document) { document.cues.asSequence().filter { it.text.isNotBlank() }.take(3).toList() }
        preview.forEach { cue ->
          Text(cue.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        TextButton(
          modifier = Modifier.align(Alignment.CenterHorizontally),
          enabled = offset != null,
          onClick = {
            if (offset != null) {
              if (offset != binding.offsetMs) track.save(binding.copy(offsetMs = offset))
              onRead()
            }
          },
        ) {
          Text(stringResource(R.string.caption_apply), fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
