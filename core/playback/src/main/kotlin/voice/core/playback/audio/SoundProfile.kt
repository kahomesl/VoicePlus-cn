// SPDX-License-Identifier: GPL-3.0-only
// Preset gains and frequency centres from Clio contributors. See app/src/main/assets/licenses/Clio-audio.md.
package voice.core.playback.audio

import kotlinx.serialization.Serializable

enum class SoundPreset(val bands: List<Int>) {
  Flat(List(10) { 0 }),
  Vocal(listOf(-8, -6, 0, -3, 0, 4, 7, 6, 2, 0)),
  Treble(listOf(-6, -4, 0, 0, 1, 2, 5, 6, 6, 4)),
  BassCut(listOf(-12, -12, -8, -4, 0, 0, 0, 0, 0, 0)),
  DeEsser(listOf(0, 0, 0, 0, 0, 0, -2, -6, -8, -5)),
  Custom(emptyList()),
}

val bandFrequencies = listOf(31, 63, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

@Serializable
data class SoundProfile(
  val enabled: Boolean = false,
  val preset: SoundPreset = SoundPreset.Flat,
  val custom: List<Int> = SoundPreset.Flat.bands,
  val boost: Float = 0f,
) {
  init {
    require(custom.size == 10 && custom.all { it in -12..12 } && boost in 0f..18f)
  }

  val bands: List<Int> get() = if (preset == SoundPreset.Custom) custom else preset.bands

  val canEditBands: Boolean get() = enabled && preset == SoundPreset.Custom

  fun withBand(
    index: Int,
    gain: Int,
  ): SoundProfile {
    if (!canEditBands) return this
    return copy(custom = custom.toMutableList().apply { set(index, gain.coerceIn(-12, 12)) })
  }
}
