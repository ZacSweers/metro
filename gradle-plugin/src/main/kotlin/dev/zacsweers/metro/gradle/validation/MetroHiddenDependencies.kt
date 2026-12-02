// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.validation

import dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi
import dev.zacsweers.metro.gradle.MetroPluginExtension
import dev.zacsweers.metro.gradle.capitalizeUS
import java.io.Serializable
import java.util.concurrent.Callable
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ComponentIdentifier
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.result.DependencyResult
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.artifacts.result.ResolvedVariantResult
import org.gradle.api.artifacts.type.ArtifactTypeDefinition
import org.gradle.api.provider.Provider
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

/**
 * Wires validation to this compilation's dependency configurations. Runtime outputs of the consumer
 * itself are excluded so checks can still run when its graph won't compile.
 */
@OptIn(ExperimentalMetroGradleApi::class, ExperimentalKotlinGradlePluginApi::class)
internal fun registerHiddenDependencyTasks(
  project: Project,
  extension: MetroPluginExtension,
  compilation: KotlinCompilation<*>,
) {
  val runtimeName = compilation.runtimeDependencyConfigurationName ?: return
  val segments = listOf(compilation.target.name, compilation.name).filter(String::isNotBlank)
  val taskQualifier = segments.joinToString("") { it.capitalizeUS() }
  val compilationPath = segments.joinToString("/")
  val isAndroid = compilation.platformType == KotlinPlatformType.androidJvm
  val isJvm = compilation.platformType == KotlinPlatformType.jvm

  val compileConfiguration =
    project.configurations.named(compilation.compileDependencyConfigurationName)
  val runtimeConfiguration = project.configurations.named(runtimeName)

  // Artifact filters read these providers for every component. Cache each graph on its first read.
  val compileIds =
    project.objects.setProperty(String::class.java).apply {
      set(
        compileConfiguration
          .flatMap { it.incoming.resolutionResult.rootComponent }
          .map { dependencyGraph(it).paths.keys },
      )
      finalizeValueOnRead()
    }

  val runtimeGraph =
    project.objects.property(MetroDependencyGraph::class.java).apply {
      set(
        runtimeConfiguration
          .flatMap { it.incoming.resolutionResult.rootComponent }
          .map { root ->
            val hasSameProjectVariant = root.dependents.any { !it.isConstraint }
            val filterSameProjectVariant = isJvm && hasSameProjectVariant
            val visibleCompileIds =
              if (filterSameProjectVariant) {
                compileIds.get()
              } else {
                null
              }
            dependencyGraph(root, visibleCompileIds)
          },
      )
      finalizeValueOnRead()
    }

  val checkTask =
    project.tasks.register(
      "check${taskQualifier}MetroHiddenDependencies",
      CheckHiddenMetroDependenciesTask::class.java,
    ) { task ->
      val associatedOutputs =
        project.files(compilation.allAssociatedCompilations.map { it.output.classesDirs })
      val incoming = runtimeConfiguration.get().incoming
      val artifactViews = buildList {
        add(
          incoming.artifactView { view ->
            view.componentFilter { id ->
              val key = componentKey(id)
              val hidden = key !in compileIds.get()
              val androidVariant = isAndroid && key in runtimeGraph.get().androidComponents
              val hasComponent = id is ModuleComponentIdentifier || id is ProjectComponentIdentifier
              if (runtimeGraph.get().filtersSameProjectVariant && hasComponent) {
                return@componentFilter hidden && key in runtimeGraph.get().paths
              }

              hidden && !androidVariant
            }
          },
        )
        if (isAndroid) {
          // Android components need a specific artifact type to disambiguate AGP's runtime outputs.
          add(
            incoming.artifactView { view ->
              view.attributes.attribute(
                ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE,
                "android-classes-jar",
              )
              view.componentFilter { id ->
                val key = componentKey(id)
                val hidden = key !in compileIds.get()
                val androidVariant = key in runtimeGraph.get().androidComponents
                hidden && androidVariant
              }
            },
          )
        }
      }

      task.description = "Checks dependencies with hidden Metro hints for $compilationPath"
      task.compileComponentIds.set(compileIds)
      task.runtimeDependencyPaths.set(runtimeGraph.map { it.paths })
      for (view in artifactViews) {
        val artifacts = view.artifacts
        task.runtimeArtifacts.addAll(
          artifacts.resolvedArtifacts.map { resolved ->
            // Associated compilation outputs aren't in the dependency component graph.
            val visibleFiles = associatedOutputs.files
            resolved
              .filter { it.file !in visibleFiles }
              .map { artifact ->
                val id = artifact.id.componentIdentifier
                MetroValidationArtifact(componentKey(id), id.displayName, artifact.file)
              }
          },
        )
        // Keep the original file collections so Gradle sees each producer's task dependencies.
        task.runtimeFiles.from(artifacts.artifactFiles.minus(associatedOutputs))
      }
      task.scopes.set(extension.hiddenDependencies.scopes)
      val interop = extension.interop
      task.hintFormats.add(HintFormat.METRO)
      task.hintFormats.addAll(interop.includeHiltAnnotations.formatIfEnabled(HintFormat.HILT))
      task.reportFile.convention(
        project.layout.buildDirectory.file(
          "reports/metro/$compilationPath/hidden-dependencies.txt",
        ),
      )
    }

  compilation.compileTaskProvider.configure { task ->
    task.finalizedBy(
      Callable {
        if (extension.hiddenDependencies.checkOnCompile.get()) {
          listOf(checkTask)
        } else {
          emptyList()
        }
      },
    )
  }
}

/** Interop formats are checked only when Metro reads them. */
private fun Provider<Boolean>.formatIfEnabled(format: HintFormat): Provider<Set<HintFormat>> =
  map { enabled ->
    if (enabled) {
      setOf(format)
    } else {
      emptySet()
    }
  }

/** Plain values from resolution. Provider mappings expose only strings and sets to task inputs. */
private data class MetroDependencyGraph(
  val paths: Map<String, String>,
  val androidComponents: Set<String>,
  val filtersSameProjectVariant: Boolean,
) : Serializable

/**
 * Matches the same logical module across compile and runtime. A different resolved version does not
 * turn an already visible module into a hidden dependency. Project keys retain the build path.
 */
private fun componentKey(id: ComponentIdentifier): String =
  when (id) {
    is ModuleComponentIdentifier -> "module:${id.group}:${id.module}"
    is ProjectComponentIdentifier -> "project:${id.buildTreePath}"
    else -> id.displayName
  }

/**
 * Chooses one shortest resolved path per component. Cycles and diamond paths stop at first visit.
 * Android variants are identified from AGP's published attribute, which also covers non-KMP
 * modules.
 */
private fun dependencyGraph(
  root: ResolvedComponentResult,
  visibleCompileIds: Set<String>? = null,
): MetroDependencyGraph {
  val rootPath = root.id.displayName
  val paths = mutableMapOf(componentKey(root.id) to rootPath)
  val androidComponents = mutableSetOf<String>()
  val visited = mutableSetOf<ResolvedVariantResult>()
  val pending = ArrayDeque<Pair<ResolvedDependencyResult, String>>()

  // The compilation and its dependency on another local variant share a project component.
  val rootDependencies =
    if (visibleCompileIds != null) {
      val incomingVariants =
        root.dependents.filterNot { it.isConstraint }.mapTo(mutableSetOf()) { it.resolvedVariant }
      root.variants.filterNot { it in incomingVariants }.flatMap(root::getDependenciesForVariant)
    } else {
      root.dependencies
    }

  fun enqueue(dependencies: Collection<DependencyResult>, path: String) {
    for (dependency in dependencies) {
      if (dependency is ResolvedDependencyResult && !dependency.isConstraint) {
        pending.add(dependency to path)
      }
    }
  }

  enqueue(rootDependencies, rootPath)
  while (pending.isNotEmpty()) {
    val (edge, parentPath) = pending.removeFirst()
    val selected = edge.selected
    val variant = edge.resolvedVariant
    if (!visited.add(variant)) {
      continue
    }

    val key = componentKey(selected.id)
    val path = "$parentPath -> ${selected.id.displayName}"
    paths.putIfAbsent(key, path)
    val isAndroidVariant =
      variant.attributes.keySet().any {
        it.name == "com.android.build.api.attributes.AgpVersionAttr"
      }
    if (isAndroidVariant) {
      androidComponents += key
    }

    val children = selected.getDependenciesForVariant(variant)
    if (selected.id == root.id && visibleCompileIds != null) {
      // Follow compile-visible dependencies to find contributions hidden behind them.
      val visible =
        children.filterIsInstance<ResolvedDependencyResult>().filter {
          componentKey(it.selected.id) in visibleCompileIds
        }
      enqueue(visible, parentPath)
    } else {
      enqueue(children, path)
    }
  }

  return MetroDependencyGraph(paths, androidComponents, visibleCompileIds != null)
}
