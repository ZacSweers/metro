// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.migration

import com.squareup.kotlinpoet.KModifier
import dev.zacsweers.metro.compiler.graph.reporting.GraphDependenciesResolver
import dev.zacsweers.metro.compiler.graph.reporting.GraphDependenciesSpec
import dev.zacsweers.metro.compiler.graph.reporting.GraphExtensionType
import dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi
import dev.zacsweers.metro.gradle.analysis.GraphMetadata
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.createParentDirectories
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlinx.serialization.json.Json
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.gradle.api.tasks.options.Option

/**
 * Generates a `Dependencies` interface for a `@GraphExtension`. The interface lists every binding
 * the extension takes from its ancestor graphs. It helps you move the extension to a standalone
 * `@DependencyGraph`. The parent graph implements the interface, and the new graph takes it as an
 * `@Includes` factory parameter.
 *
 * It's meant for one-off use from the command line. It reads the compilation's graph metadata
 * reports, so `reportsDestination` must be set.
 *
 * ```
 * ./gradlew :app:compileKotlin --rerun :app:generateMainMetroGraphDependencies --graph=ChildGraph -Pmetro.reportsDestination=metro
 * ```
 */
@ExperimentalMetroGradleApi
@UntrackedTask(because = "It writes into source directories on demand.")
public abstract class GenerateGraphDependenciesTask : DefaultTask() {

  /** The compilation's JSON reports from its `graph-metadata` directory. */
  @get:InputFiles
  @get:PathSensitive(PathSensitivity.RELATIVE)
  public abstract val graphMetadataFiles: ConfigurableFileCollection

  /** The compilation's Kotlin compile task name, for guidance messages. */
  @get:Internal public abstract val compileTaskName: Property<String>

  /** Relative `--output-dir` values resolve against this directory. */
  @get:Internal public abstract val projectDirectory: DirectoryProperty

  /** Where files go when an extension's source file isn't in this project. */
  @get:Internal public abstract val fallbackOutputDirectory: DirectoryProperty

  @get:Input
  @get:Optional
  @get:Option(
    option = "graph",
    description =
      "The @GraphExtension to generate for. Use its fully qualified name, or its simple or " +
        "nested name when that's unambiguous. Repeatable.",
  )
  public abstract val graphs: ListProperty<String>

  @get:Input
  @get:Optional
  @get:Option(
    option = "all",
    description = "Generates for every graph extension in the compilation.",
  )
  public abstract val all: Property<Boolean>

  @get:Input
  @get:Optional
  @get:Option(
    option = "output-dir",
    description =
      "Writes files under this directory in package layout. Relative paths resolve against the " +
        "project directory. By default, files go next to each extension's source file.",
  )
  public abstract val outputDir: Property<String>

  @get:Input
  @get:Optional
  @get:Option(
    option = "visibility",
    // Stricter plugin validation rejects @OptionValues on a task, so the values go here.
    description = "The interface's visibility: public or internal. Defaults to public.",
  )
  public abstract val visibility: Property<String>

  @get:Input
  @get:Optional
  @get:Option(
    option = "explicit-api",
    description =
      "Keeps explicit public modifiers. Defaults to the project's explicit API mode. Use " +
        "--no-explicit-api to drop them.",
  )
  public abstract val explicitApi: Property<Boolean>

  @get:Input
  @get:Optional
  @get:Option(
    option = "contribute",
    description =
      "Adds @ContributesTo with the parent graphs' aggregation scope. Every parent must share " +
        "exactly one scope.",
  )
  public abstract val contribute: Property<Boolean>

  @get:Input
  @get:Optional
  // Gradle takes `--dry-run` for itself and skips every task, so this uses another name.
  @get:Option(
    option = "preview",
    description = "Prints each generated file and its path without writing it.",
  )
  public abstract val preview: Property<Boolean>

  init {
    group = "metro"
    description = "Generates Dependencies interfaces for Metro graph extensions"
  }

  @TaskAction
  internal fun generate() {
    val graphNames = graphs.getOrElse(emptyList())
    val generateAll = all.getOrElse(false)
    val reports = graphMetadataFiles.map { json.decodeFromString<GraphMetadata>(it.readText()) }
    val resolver = GraphDependenciesResolver(reports)

    val hasOneSelection = graphNames.isNotEmpty() != generateAll
    if (!hasOneSelection) {
      throw GradleException(usageMessage(resolver.extensionTypes, reports.isNotEmpty()))
    }

    if (reports.isEmpty()) {
      throw GradleException(missingReportsMessage(graphNames))
    }

    val targets =
      if (generateAll) {
        resolver.extensionTypes
      } else {
        graphNames.map { name -> findExtension(resolver, name) }.distinct()
      }

    if (targets.isEmpty()) {
      logger.lifecycle("No graph extensions found in ${compileTaskName.get()}'s reports.")
      return
    }

    val visibility = parseVisibility()
    checkInterfaceNames(targets)
    val failures = targets.mapNotNull { generateFor(resolver.resolve(it), visibility) }
    if (failures.isNotEmpty()) {
      throw GradleException(
        failures.joinToString(separator = "\n", prefix = "Metro couldn't generate every file:\n") {
          "- $it"
        },
      )
    }
  }

  /** Check all selected names before writing so two extensions can't claim one interface. */
  private fun checkInterfaceNames(targets: List<GraphExtensionType>) {
    val owners = mutableMapOf<String, GraphExtensionType>()
    for (target in targets) {
      val previous = owners.put(target.interfaceFqName, target) ?: continue
      throw GradleException(
        "$previous and $target both generate ${target.interfaceName}. Rename one of the extensions.",
      )
    }
  }

  /** Generates one file. Returns a failure message so the other selected graphs can still run. */
  private fun generateFor(spec: GraphDependenciesSpec, visibility: KModifier): String? {
    val scope =
      if (contribute.getOrElse(false)) {
        if (spec.typeParameters.isNotEmpty()) {
          return "${spec.extension.fqName}: --contribute can't supply type arguments. Implement ${spec.interfaceName} on the parent directly."
        }

        sharedParentScope(spec) ?: return contributeFailure(spec)
      } else {
        null
      }

    val rendered =
      GraphDependenciesRenderer.render(
        spec,
        visibility,
        explicitApi = explicitApi.getOrElse(false),
        contributeToScope = scope,
      )
    val destination = destinationFor(spec, rendered)
    val path = destination.path

    if (preview.getOrElse(false)) {
      logger.lifecycle("Would write ${path.absolutePathString()}")
      logger.lifecycle(rendered.source)
    } else {
      overwriteProblem(path, spec.extension)?.let {
        return it
      }
      path.createParentDirectories().writeText(rendered.source)
      logger.lifecycle("Wrote ${path.absolutePathString()}")
    }

    logSummary(spec, rendered, destination)
    return null
  }

  /** A matching file name alone can't distinguish a nested extension from a top-level one. */
  private fun overwriteProblem(path: Path, extension: GraphExtensionType): String? {
    if (!path.exists()) {
      return null
    }

    val existing = path.readText()
    val label = "$extension: ${path.absolutePathString()}"
    return when {
      !existing.contains(GraphDependenciesRenderer.GENERATED_MARKER) ->
        "$label exists and wasn't generated by this task. Move it away or delete it, then run the task again."
      !existing.contains(extension.interfaceOrigin) -> "$label was generated for another extension."
      else -> null
    }
  }

  private fun logSummary(
    spec: GraphDependenciesSpec,
    rendered: RenderedGraphDependencies,
    destination: Destination,
  ) {
    val extensionName = spec.extension.fqName
    val count = spec.accessors.size
    val accessorWord =
      if (count == 1) {
        "accessor"
      } else {
        "accessors"
      }
    logger.lifecycle("  $extensionName: $count $accessorWord")

    if (spec.accessors.isEmpty()) {
      logger.lifecycle(
        "  $extensionName takes no bindings from its parents, so the interface is empty.",
      )
    }

    if (destination.isFallback) {
      logger.lifecycle(
        "  The source file of $extensionName isn't in this project. Move the file next to it.",
      )
    }

    val accessorNotes =
      spec.accessors.flatMap { accessor -> accessor.notes.map { "${accessor.name}: $it" } }
    val notes = spec.notes + rendered.notes + accessorNotes
    if (notes.isNotEmpty()) {
      logger.lifecycle("  Notes:")
      for (note in notes) {
        logger.lifecycle("    - $note")
      }
    }
  }

  private fun destinationFor(
    spec: GraphDependenciesSpec,
    rendered: RenderedGraphDependencies,
  ): Destination {
    val projectDir = projectDirectory.get().asFile.toPath()
    val outputDirOption = outputDir.orNull
    if (outputDirOption != null) {
      val root = projectDir.resolve(outputDirOption)
      return Destination(root.resolve(rendered.relativePath), isFallback = false)
    }

    // Shared source directories and reports from another checkout can point outside the project.
    val sourceFile = spec.sourceFile?.let(::Path)?.takeIf { it.isRegularFile() }?.toRealPath()
    if (sourceFile != null && sourceFile.startsWith(projectDir.toRealPath())) {
      val sibling = sourceFile.resolveSibling("${spec.interfaceName}.kt")
      return Destination(sibling, isFallback = false)
    }

    val fallback = fallbackOutputDirectory.get().asFile.toPath().resolve(rendered.relativePath)
    return Destination(fallback, isFallback = true)
  }

  private fun parseVisibility(): KModifier {
    val value = visibility.getOrElse("public")
    return when (value.lowercase()) {
      "public" -> KModifier.PUBLIC
      "internal" -> KModifier.INTERNAL
      else ->
        throw GradleException("Unknown --visibility value '$value'. Use one of: public, internal")
    }
  }

  /** A contributed interface needs exactly one scope shared by all parents. */
  private fun sharedParentScope(spec: GraphDependenciesSpec): String? =
    spec.parents
      .map { it.aggregationScopes.toSet() }
      .reduceOrNull { shared, scopes -> shared intersect scopes }
      ?.singleOrNull()

  private fun contributeFailure(spec: GraphDependenciesSpec): String {
    val parents =
      spec.parents.joinToString { parent ->
        val scopes = parent.aggregationScopes.ifEmpty { listOf("no scopes") }
        "${parent.graph} (${scopes.joinToString()})"
      }
    return "${spec.extension.fqName}: --contribute needs exactly one aggregation scope that " +
      "every parent shares. Parents: $parents."
  }

  private fun findExtension(resolver: GraphDependenciesResolver, name: String): GraphExtensionType {
    val matches = resolver.matchingExtensions(name)
    return when (matches.size) {
      1 -> matches.single()
      0 ->
        throw GradleException(
          "No graph extension matches '$name'.\n" + availableExtensions(resolver.extensionTypes),
        )
      else ->
        throw GradleException(
          "More than one graph extension matches '$name'. Use one of these names:\n" +
            matches.joinToString("\n") { "  $it" },
        )
    }
  }

  private fun usageMessage(extensions: List<GraphExtensionType>, hasReports: Boolean): String {
    return buildString {
      appendLine("Pass exactly one of --graph=<name> or --all.")
      appendLine()
      appendLine("Usage: ./gradlew $path --graph=<name> [--graph=<name>...]")
      appendLine("       ./gradlew $path --all")
      if (hasReports) {
        appendLine()
        append(availableExtensions(extensions))
      }
    }
  }

  private fun missingReportsMessage(graphNames: List<String>): String {
    val selection =
      if (graphNames.isEmpty()) {
        "--all"
      } else {
        graphNames.joinToString(" ") { "--graph=$it" }
      }
    val compileTaskPath = path.removeSuffix(name) + compileTaskName.get()
    return buildString {
      appendLine("No Metro graph reports found for ${compileTaskName.get()}.")
      appendLine(
        "This task reads the compiler's graph reports, so reports must be enabled. The compile " +
          "task needs --rerun because the Kotlin Gradle plugin doesn't track the reports " +
          "destination as an input. Run:",
      )
      appendLine()
      append(
        "  ./gradlew $compileTaskPath --rerun $path $selection " +
          "-Pmetro.reportsDestination=metro",
      )
    }
  }

  private fun availableExtensions(extensions: List<GraphExtensionType>): String {
    if (extensions.isEmpty()) {
      return "The reports contain no graph extensions."
    }
    return "Available graph extensions:\n" + extensions.joinToString("\n") { "  ${it.fqName}" }
  }

  private class Destination(val path: Path, val isFallback: Boolean)

  private companion object {
    val json = Json { ignoreUnknownKeys = true }
  }
}
