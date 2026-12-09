package voice.features.settings

internal sealed interface SettingsViewEffect {
  data class ScanFinished(val pendingBooks: Int) : SettingsViewEffect
  data object ScanFailed : SettingsViewEffect
  data object DeveloperMenuUnlocked : SettingsViewEffect
}
