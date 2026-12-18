plugins {
  id("voice.library")
  id("voice.compose")
  alias(libs.plugins.metro)
}

dependencies {
  implementation(projects.core.common)
  implementation(projects.navigation)
  implementation(projects.core.strings)
  implementation(projects.core.featureflag)
  implementation(projects.core.playback)
  implementation(projects.core.scanner)
  implementation(projects.core.ui)
  implementation(projects.core.data.api)

  implementation(libs.androidxCore)
  implementation(libs.appCompat)
  implementation(libs.lifecycle.compose)
  implementation(libs.aboutlibraries.core)
  implementation(libs.okhttp)
  implementation(libs.serialization.json)

  testImplementation(libs.molecule)
  testImplementation(libs.turbine)
}
