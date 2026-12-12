// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.migration

import dev.zacsweers.metro.compiler.graph.reporting.GraphDependenciesResolver
import dev.zacsweers.metro.compiler.graph.reporting.GraphDependenciesSpec
import dev.zacsweers.metro.compiler.graph.reporting.GraphExtensionLookup
import dev.zacsweers.metro.compiler.graph.reporting.GraphExtensionType
import dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi
import dev.zacsweers.metro.gradle.analysis.GraphMetadata
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.createParentDirectories
import kotlin.io.path.exists
import kotlin.io.path.extension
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

  /** Whether the project uses explicit API mode. It's the default for [explicitApi]. */
  @get:Input public abstract val projectExplicitApi: Property<Boolean>

  /** The compilation's Kotlin compile task name, for guidance messages. */
  @get:Internal public abstract val compileTaskName: Property<String>

  /** The Gradle project path, for guidance messages. */
  @get:Internal public abstract val projectPath: Property<String>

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
    val reports = readReports()

    val hasOneSelection = graphNames.isNotEmpty() != generateAll
    if (!hasOneSelection) {
      throw GradleException(usageMessage(reports))
    }

    if (reports.isEmpty()) {
      throw GradleException(missingReportsMessage(graphNames))
    }

    val resolver = GraphDependenciesResolver(reports)
    for (problem in resolver.problems) {
      logger.warn("Metro graph reports: $problem")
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

    val options = renderOptions()
    val failures = mutableListOf<String>()
    val specs = targets.map(resolver::resolve)
    checkInterfaceNames(specs)
    for (spec in specs) {
      val failure = generateFor(spec, options)
      if (failure != null) {
        failures += failure
      }
    }

    if (failures.isNotEmpty()) {
      throw GradleException(
        failures.joinToString(separator = "\n", prefix = "Metro couldn't generate every file:\n") {
          "- $it"
        },
      )
    }
  }

  /** Check all selected names before writing so two extensions can't claim one interface. */
  private fun checkInterfaceNames(specs: List<GraphDependenciesSpec>) {
    val owners = mutableMapOf<Pair<String, String>, GraphExtensionType>()
    for (spec in specs) {
      val name = spec.extension.packageName to spec.interfaceName
      val previous = owners.put(name, spec.extension)
      if (previous != null) {
        throw GradleException(
          "$previous and ${spec.extension} both generate ${spec.interfaceName}. Rename one of the extensions.",
        )
      }
    }
  }

  /** Generates one file. Returns a failure message, or null when it succeeds. */
  private fun generateFor(
    spec: GraphDependenciesSpec,
    baseOptions: GraphDependenciesRenderOptions,
  ): String? {
    val extensionName = spec.extension.fqName

    var options = baseOptions
    if (contribute.getOrElse(false)) {
      val scope = sharedParentScope(spec)
      if (scope == null) {
        return contributeFailure(spec)
      }
      options = baseOptions.copy(contributeToScope = scope)
    }

    val rendered = GraphDependenciesRenderer.render(spec, options)
    val destination = destinationFor(spec, rendered)

    val path = destination.path
    if (preview.getOrElse(false)) {
      logger.lifecycle("Would write ${path.absolutePathString()}")
      logger.lifecycle(rendered.source)
      logSummary(spec, rendered, destination)
      return null
    }

    if (path.exists()) {
      val existing = path.readText()
      val isGenerated = existing.contains(GraphDependenciesRenderer.GENERATED_MARKER)
      if (!isGenerated) {
        return "$extensionName: ${path.absolutePathString()} exists and wasn't generated by this " +
          "task. Move it away or delete it, then run the task again."
      }
      if (!existing.contains(GraphDependenciesRenderer.origin(extensionName))) {
        return "$extensionName: ${path.absolutePathString()} was generated for another extension."
      }
    }

    path.createParentDirectories().writeText(rendered.source)
    logger.lifecycle("Wrote ${path.absolutePathString()}")
    logSummary(spec, rendered, destination)
    return null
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
    val outputDirOption = outputDir.orNull
    if (outputDirOption != null) {
      val root = projectDirectory.get().asFile.toPath().resolve(outputDirOption)
      return Destination(root.resolve(rendered.relativePath), isFallback = false)
    }

    val sourceFile = spec.sourceFile?.let(::Path)
    if (sourceFile != null && sourceFile.isRegularFile()) {
      val sibling = sourceFile.resolveSibling("${spec.interfaceName}.kt")
      return Destination(sibling, isFallback = false)
    }

    val fallback = fallbackOutputDirectory.get().asFile.toPath().resolve(rendered.relativePath)
    return Destination(fallback, isFallback = true)
  }

  private fun renderOptions(): GraphDependenciesRenderOptions {
    val visibilityValue = visibility.getOrElse("public")
    val parsedVisibility =
      when (visibilityValue.lowercase()) {
        "public" -> DependenciesVisibility.PUBLIC
        "internal" -> DependenciesVisibility.INTERNAL
        else -> {
          throw GradleException(
            "Unknown --visibility value '$visibilityValue'. Use one of: " +
              VISIBILITY_VALUES.joinToString(),
          )
        }
      }

    val useExplicitApi = explicitApi.orElse(projectExplicitApi).getOrElse(false)
    return GraphDependenciesRenderOptions(parsedVisibility, explicitApi = useExplicitApi)
  }

  /**
   * Returns the one aggregation scope every parent shares, or null when there isn't exactly one.
   */
  private fun sharedParentScope(spec: GraphDependenciesSpec): String? {
    if (spec.parents.isEmpty()) {
      return null
    }

    val shared =
      spec.parents
        .map { it.aggregationScopes.toSet() }
        .reduce { scopes, parentScopes -> scopes intersect parentScopes }
    return shared.singleOrNull()
  }

  private fun contributeFailure(spec: GraphDependenciesSpec): String {
    val parents =
      if (spec.parents.isEmpty()) {
        "no parent graphs"
      } else {
        spec.parents.joinToString { parent ->
          val scopes = parent.aggregationScopes.ifEmpty { listOf("no scopes") }
          "${parent.graph} (${scopes.joinToString()})"
        }
      }
    return "${spec.extension.fqName}: --contribute needs exactly one aggregation scope that " +
      "every parent shares. Parents: $parents."
  }

  private fun findExtension(resolver: GraphDependenciesResolver, name: String): GraphExtensionType {
    return when (val lookup = resolver.findExtension(name)) {
      is GraphExtensionLookup.Found -> lookup.extension
      is GraphExtensionLookup.Ambiguous -> {
        throw GradleException(
          "More than one graph extension matches '$name'. Use one of these names:\n" +
            lookup.candidates.joinToString("\n") { "  ${it.fqName}" },
        )
      }
      is GraphExtensionLookup.NotFound -> {
        throw GradleException(
          "No graph extension matches '$name'.\n" + availableExtensions(lookup.available),
        )
      }
    }
  }

  private fun readReports(): List<GraphMetadata> {
    return graphMetadataFiles.files
      .map { it.toPath() }
      .filter { it.isRegularFile() && it.extension == "json" }
      .sorted()
      .mapNotNull { path ->
        try {
          json.decodeFromString<GraphMetadata>(path.readText())
        } catch (e: IllegalArgumentException) {
          // Serialization failures are IllegalArgumentExceptions too.
          logger.warn("Skipping Metro graph report ${path.absolutePathString()}: ${e.message}")
          null
        }
      }
  }

  private fun usageMessage(reports: List<GraphMetadata>): String {
    return buildString {
      appendLine("Pass exactly one of --graph=<name> or --all.")
      appendLine()
      appendLine("Usage: ./gradlew ${taskPath()} --graph=<name> [--graph=<name>...]")
      appendLine("       ./gradlew ${taskPath()} --all")
      if (reports.isNotEmpty()) {
        appendLine()
        append(availableExtensions(GraphDependenciesResolver(reports).extensionTypes))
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
    val compileTaskPath = taskPath(compileTaskName.get())
    return buildString {
      appendLine("No Metro graph reports found for ${compileTaskName.get()}.")
      appendLine(
        "This task reads the compiler's graph reports, so reports must be enabled. The compile " +
          "task needs --rerun because the Kotlin Gradle plugin doesn't track the reports " +
          "destination as an input. Run:",
      )
      appendLine()
      append(
        "  ./gradlew $compileTaskPath --rerun ${taskPath()} $selection " +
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

  private fun taskPath(taskName: String = name): String {
    val path = projectPath.get()
    return if (path == ":") {
      ":$taskName"
    } else {
      "$path:$taskName"
    }
  }

  private class Destination(val path: Path, val isFallback: Boolean)

  private companion object {
    val VISIBILITY_VALUES = listOf("public", "internal")

    val json = Json { ignoreUnknownKeys = true }
  }
}
