// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import javax.inject.Inject
import kotlin.text.set
import org.gradle.api.Project
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JsModuleKind.MODULE_UMD
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.kotlinExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

abstract class MetroProjectExtension
@Inject
constructor(private val project: Project, objects: ObjectFactory) {
  abstract val jvmTarget: Property<String>
  val languageVersion: Property<KotlinVersion> =
    objects.property(KotlinVersion::class.java).convention(KotlinVersion.DEFAULT)
  val apiVersion: Property<KotlinVersion> =
    objects.property(KotlinVersion::class.java).convention(KotlinVersion.DEFAULT)
  val progressiveMode: Property<Boolean> =
    objects
      .property(Boolean::class.java)
      .convention(languageVersion.map { it >= KotlinVersion.DEFAULT })

  /*
   * Here's the main hierarchy of variants. Any `expect` functions in one level of the tree are
   * `actual` functions in a (potentially indirect) child node.
   *
   * ```
   *   common
   *   |-- commonJvm
   *   |   |-- jvm
   *   |   '-- android
   *   |-- js
   *   '-- native
   *       |- unix
   *       |   |-- apple
   *       |   |   |-- iosArm64
   *       |   |   |-- iosX64
   *       |   |   |-- tvosArm64
   *       |   |   |-- watchosArm64
   *       |   |   '-- watchosX86
   *       |   '-- linux
   *       |       '-- linuxX64
   *       '-- mingw
   *           '-- mingwX64
   * ```
   *
   * Every child of `unix` also includes a source set that depends on the pointer size:
   *
   *  * `sizet32` for watchOS, including watchOS 64-bit architectures
   *  * `sizet64` for everything else
   */
  fun configureCommonKmpTargets(
    jsModuleName: String,
    isComposeTarget: Boolean = false,
    requiresAndroidXDeps: Boolean = false,
  ) {
    project.pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
      val usesAndroidX = isComposeTarget || requiresAndroidXDeps
      val minSdkKey =
        if (usesAndroidX) {
          "android-minSdkAndroidX"
        } else {
          "android-minSdkRuntime"
        }
      val runtimeMinSdk = project.catalogVersion(minSdkKey).toInt()

      with(project.kotlinExtension as KotlinMultiplatformExtension) {
        targets.withType(KotlinMultiplatformAndroidLibraryTarget::class.java).configureEach {
          minSdk = runtimeMinSdk

          // Keep the new AARs usable by apps that compiled against the JVM jars with older SDKs.
          aarMetadata { minCompileSdk = runtimeMinSdk }
        }

        jvm()
        js {
          outputModuleName.set("$jsModuleName-js")
          compilations.configureEach {
            compileTaskProvider.configure {
              compilerOptions {
                moduleKind.set(MODULE_UMD)
                sourceMap.set(true)
              }
            }
          }
          nodejs { testTask { useMocha { timeout = "30s" } } }
          browser()
          binaries.executable()
        }

        @OptIn(ExperimentalWasmDsl::class)
        wasmJs {
          outputModuleName.set("$jsModuleName-wasmjs")
          binaries.executable()
          browser {}
        }

        if (!usesAndroidX) {
          @OptIn(ExperimentalWasmDsl::class)
          wasmWasi {
            binaries.executable()
            @Suppress("DEPRECATION") nodejs()
            // TODO after raising to 2.5.0 we can do this
            // wasmtime()
          }
        }

        /////// Native targets
        // Sourced from https://kotlinlang.org/docs/native-target-support.html
        if (isComposeTarget) {
          // Compose-supported native targets
          macosArm64()
          iosSimulatorArm64()
          iosArm64()
          linuxX64()
        } else {
          // Tier 1
          macosArm64()
          iosSimulatorArm64()
          iosArm64()

          // Tier 2
          linuxX64()
          linuxArm64()
          watchosSimulatorArm64()
          watchosArm64()
          tvosSimulatorArm64()
          tvosArm64()

          // Tier 3
          mingwX64()
          if (!usesAndroidX) {
            iosX64()
            @Suppress("DEPRECATION") androidNativeArm32()
            @Suppress("DEPRECATION") androidNativeArm64()
            @Suppress("DEPRECATION") androidNativeX86()
            @Suppress("DEPRECATION") androidNativeX64()
            watchosDeviceArm64()
          }
        }

        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        applyDefaultHierarchyTemplate {
          common {
            group("wasm") {
              withWasmJs()
              if (!usesAndroidX) {
                withWasmWasi()
              }
            }
            group("web") {
              withJs()
              withWasmJs()
              if (!usesAndroidX) {
                withWasmWasi()
              }
            }
            group("nonWeb") {
              group("commonJvm") {
                // Kotlin 2.3.0 skips the Android KMP plugin in withAndroidTarget().
                withCompilations { it.platformType == KotlinPlatformType.androidJvm }
                withJvm()
              }
              withNative()
            }
          }
        }

        targets
          .matching {
            it.platformType == KotlinPlatformType.js || it.platformType == KotlinPlatformType.wasm
          }
          .configureEach {
            compilations.configureEach {
              compileTaskProvider.configure {
                compilerOptions {
                  freeCompilerArgs.add(
                    "-Xklib-duplicated-unique-name-strategy=allow-all-with-warning",
                  )
                }
              }
            }
          }
      }
    }
  }
}
