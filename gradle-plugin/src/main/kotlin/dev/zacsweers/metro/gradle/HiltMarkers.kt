// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle

import dev.zacsweers.metro.gradle.validation.MetroHintScanner
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.transform.CacheableTransform
import org.gradle.api.artifacts.transform.InputArtifact
import org.gradle.api.artifacts.transform.TransformAction
import org.gradle.api.artifacts.transform.TransformOutputs
import org.gradle.api.artifacts.transform.TransformParameters
import org.gradle.api.artifacts.type.ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE
import org.gradle.api.file.FileCollection
import org.gradle.api.file.FileSystemLocation
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Classpath

private const val HILT_MARKERS = "metro-hilt-markers"

/** Only changes to the set of markers or their components require rediscovery. */
@CacheableTransform
internal abstract class HiltMarkers : TransformAction<TransformParameters.None> {
  @get:InputArtifact @get:Classpath abstract val artifact: Provider<FileSystemLocation>

  override fun transform(outputs: TransformOutputs) {
    val file = artifact.get().asFile

    // A file dependency can be absent until a producer creates it.
    if (!file.exists()) {
      return
    }

    val entries = MetroHintScanner.findHiltMarkers(file)
    if (entries.isNotEmpty()) {
      outputs.file("hilt-markers.txt").writeText(entries.sorted().joinToString("\n"))
    }
  }
}

/** Gradle applies this once per project across all JVM and Android compilations. */
internal class HiltMarkerTransformsPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    for (type in listOf("jar", "aar", "directory")) {
      target.dependencies.registerTransform(HiltMarkers::class.java) { spec ->
        spec.from.attribute(ARTIFACT_TYPE_ATTRIBUTE, type)
        spec.to.attribute(ARTIFACT_TYPE_ATTRIBUTE, HILT_MARKERS)
      }
    }
  }
}

internal fun Project.hiltMarkers(libraries: FileCollection): FileCollection {
  // Use the task's actual libraries, including directories and associated compilation outputs.
  val classpath = configurations.detachedConfiguration(dependencies.create(libraries))
  return classpath.incoming
    .artifactView { view ->
      view.attributes.attribute(ARTIFACT_TYPE_ATTRIBUTE, HILT_MARKERS)
    }
    .files
}
