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
            val visibleIds = compileIds.get()
            dependencyGraph(root) { it in visibleIds }
          },
      )
      finalizeValueOnRead()
    }

  /**
   * A component is checked when it's missing from the compile classpath and the runtime walk
   * reaches it. File dependencies have no component in the resolved graph. They always count as
   * reached.
   */
  fun isHiddenFromCompile(id: ComponentIdentifier): Boolean {
    val key = componentKey(id)
    if (key in compileIds.get()) {
      return false
    }

    val isGraphComponent = id is ModuleComponentIdentifier || id is ProjectComponentIdentifier
    return !isGraphComponent || key in runtimeGraph.get().paths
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
              val androidVariant =
                isAndroid && componentKey(id) in runtimeGraph.get().androidComponents
              isHiddenFromCompile(id) && !androidVariant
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
                val androidVariant = componentKey(id) in runtimeGraph.get().androidComponents
                isHiddenFromCompile(id) && androidVariant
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
      val hilt = extension.interop.hilt
      val hasMarkers =
        hilt.automaticDiscovery.zip(hilt.names) { automatic, names ->
          automatic || names.isNotEmpty()
        }
      val checkHilt = hilt.enabled.zip(hasMarkers) { enabled, markers -> enabled && markers }
      task.hintFormats.add(HintFormat.METRO)
      task.hintFormats.addAll(checkHilt.formatIfEnabled(HintFormat.HILT))
      task.hiltDeclarations.set(hilt.names)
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
 * Walks the resolved graph from the root configuration and records one path per component. Cycles
 * and diamond paths stop at first visit.
 *
 * A project can depend on another variant of itself, like test fixtures on main, or a custom source
 * set on `project(":")`. That variant's own dependencies belong to a sibling source set. The walk
 * follows them only when [isCompileVisible] accepts their component. This keeps a sibling's private
 * dependencies out of the result unless the root configuration also reaches them another way.
 * Dependencies of every other component are always followed.
 *
 * Android variants are identified from AGP's published attribute, which also covers non-KMP
 * modules.
 */
private fun dependencyGraph(
  root: ResolvedComponentResult,
  isCompileVisible: (String) -> Boolean = { true },
): MetroDependencyGraph {
  val rootPath = root.id.displayName
  val paths = mutableMapOf(componentKey(root.id) to rootPath)
  val androidComponents = mutableSetOf<String>()
  val visited = mutableSetOf<ResolvedVariantResult>()
  val pending = ArrayDeque<Pair<ResolvedDependencyResult, String>>()

  fun enqueue(dependencies: Collection<DependencyResult>, path: String) {
    for (dependency in dependencies) {
      if (dependency is ResolvedDependencyResult && !dependency.isConstraint) {
        pending.add(dependency to path)
      }
    }
  }

  enqueue(rootConfigurationDependencies(root), rootPath)

  while (pending.isNotEmpty()) {
    val [edge, parentPath] = pending.removeFirst()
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
    val isSiblingVariant = selected.id == root.id
    if (isSiblingVariant) {
      // Paths skip the sibling hop because it's the same project as the root.
      val visible =
        children.filterIsInstance<ResolvedDependencyResult>().filter {
          isCompileVisible(componentKey(it.selected.id))
        }
      enqueue(visible, parentPath)
    } else {
      enqueue(children, path)
    }
  }

  return MetroDependencyGraph(paths, androidComponents)
}

/**
 * Returns the dependencies declared by the resolved configuration itself.
 * [ResolvedComponentResult.getDependencies] also includes the dependencies of every other selected
 * variant of the root project. The root configuration's variant is the one no dependency selects.
 */
private fun rootConfigurationDependencies(root: ResolvedComponentResult): List<DependencyResult> {
  val siblingVariants =
    root.dependents.filterNot { it.isConstraint }.mapTo(mutableSetOf()) { it.resolvedVariant }
  val rootVariants = root.variants.filterNot { it in siblingVariants }
  if (rootVariants.isEmpty()) {
    return root.dependencies.toList()
  }

  return rootVariants.flatMap(root::getDependenciesForVariant)
}
