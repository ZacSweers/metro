// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
plugins {
  alias(libs.plugins.android.test)
  alias(libs.plugins.baselineProfile)
}

group = "dev.zacsweers.metro.samples"

val useConnectedDevice =
  providers
    .gradleProperty("metro.baselineProfile.useConnectedDevice")
    .map(String::toBoolean)
    .getOrElse(false)
val deviceApi = libs.versions.android.targetSdk.get().toInt()
val deviceName = "pixel10Api$deviceApi"

android {
  namespace = "dev.zacsweers.sample.station.generator"
  targetProjectPath = ":station:app"
  defaultConfig { testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }

  testOptions.managedDevices.localDevices {
    create(deviceName) {
      device = "Pixel 10"
      sdkVersion = deviceApi
      systemImageSource = "google_apis"
    }
  }
}

baselineProfile {
  useConnectedDevices = useConnectedDevice
  enableEmulatorDisplay = false

  if (!useConnectedDevice) {
    managedDevices += deviceName
  }
}

dependencies {
  implementation(libs.androidx.benchmark.macro)
  implementation(libs.androidx.test.runner)
  implementation(libs.androidx.test.ext.junit)
  implementation(libs.androidx.test.uiautomator)
}
