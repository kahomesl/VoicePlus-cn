plugins {
  id("voice.library")
  id("voice.compose")
  alias(libs.plugins.metro)
}

android {
  androidResources.enable = true
}

dependencies {
  api(libs.backdrop)
  api(libs.datastore)
  implementation(libs.coil)
  implementation(libs.okhttp)
  implementation(libs.palette)
  implementation(libs.appCompat)
  implementation(projects.core.data.api)
  implementation(projects.core.initializer)
  implementation(projects.core.strings)
  implementation(libs.lifecycle.viewmodel.compose)
  implementation(libs.navigation3.ui)
}
