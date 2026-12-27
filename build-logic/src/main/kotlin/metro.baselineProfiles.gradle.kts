// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
import androidx.baselineprofile.gradle.consumer.RuleType
import androidx.baselineprofile.gradle.consumer.task.MergeBaselineProfileTask
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

apply(plugin = "androidx.baselineprofile.consumer")

if (providers.gradleProperty("metro.generateBaselineProfiles").isPresent) {
  dependencies { add("baselineProfile", "dev.zacsweers.metro.samples:generator") }

  // The multiplatform libraries share packages, so use each Android compilation's own classes.
  // This is ugly but I don't have a better solution that doesn't involve relocating a bunch of
  // classes
  pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
    val kotlin = extensions.getByType<KotlinMultiplatformExtension>()
    val compilation = kotlin.targets.getByName("android").compilations.getByName("main")
    val filters =
      compilation.output.classesDirs.elements.map { roots ->
        val names = roots.flatMap { root ->
          val dir = root.asFile
          dir
            .walkTopDown()
            .filter { it.extension == "class" }
            .map {
              it.relativeTo(dir).invariantSeparatorsPath.removeSuffix(".class").replace('/', '.')
            }
        }
        check(names.isNotEmpty()) { "No Android classes found in $roots" }

        names.sorted().map { RuleType.INCLUDE to it }
      }

    // The AndroidX filter DSL reads strings during configuration, before compilation.
    tasks.withType<MergeBaselineProfileTask>().configureEach {
      // AndroidX also uses this task type for copyBaselineProfileIntoSrc, which copies the filtered
      // rules.
      if (name == "mergeBaselineProfile") {
        filterRules.addAll(filters)
      }
    }
  }
}
