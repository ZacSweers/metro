// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.KotlinMultiplatformAndroidHostTestCompilation
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.dsl.TestExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.kotlinExtension

val jvmTargetVersion = JavaVersion.toVersion(catalogVersion("jvmTarget"))
val compileSdkRelease = catalogVersion("android-compileSdk")
val compileSdkVersion = compileSdkRelease.substringBefore('.').toInt()
val compileSdkMinorVersion = compileSdkRelease.substringAfter('.', "0").toInt()
val minSdkVersion = catalogVersion("android-minSdk").toInt()
val targetSdkVersion = catalogVersion("android-targetSdk").toInt()

pluginManager.withPlugin("com.android.kotlin.multiplatform.library") {
  pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
    (kotlinExtension as KotlinMultiplatformExtension)
      .targets
      .withType(KotlinMultiplatformAndroidLibraryTarget::class.java)
      .configureEach {
        compileSdk {
          version = release(compileSdkVersion) { minorApiLevel = compileSdkMinorVersion }
        }
        minSdk = minSdkVersion
        compilations.withType(KotlinMultiplatformAndroidHostTestCompilation::class.java) {
          targetSdk { release(compileSdkVersion) }
        }
      }
  }
}

// Configure common Android settings
fun CommonExtension.configureCommonAndroid() {
  compileSdk { version = release(compileSdkVersion) { minorApiLevel = compileSdkMinorVersion } }
  defaultConfig.minSdk = minSdkVersion
  compileOptions.sourceCompatibility = jvmTargetVersion
  compileOptions.targetCompatibility = jvmTargetVersion
}

// Android Library configuration
pluginManager.withPlugin("com.android.library") {
  extensions.configure<LibraryExtension> { configureCommonAndroid() }
}

pluginManager.withPlugin("com.android.test") {
  extensions.configure<TestExtension> {
    configureCommonAndroid()
    defaultConfig { targetSdk = targetSdkVersion }
  }
}

// Android Application configuration
pluginManager.withPlugin("com.android.application") {
  extensions.configure<ApplicationExtension> {
    configureCommonAndroid()
    defaultConfig { targetSdk = targetSdkVersion }
    buildTypes { maybeCreate("debug").apply { matchingFallbacks += listOf("release") } }
  }
}
