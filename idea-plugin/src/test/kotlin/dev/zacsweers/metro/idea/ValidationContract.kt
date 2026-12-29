// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import dev.zacsweers.metro.compiler.graph.explanation.BindingCandidateStatus
import dev.zacsweers.metro.compiler.graph.explanation.BindingExplanation
import dev.zacsweers.metro.compiler.graph.explanation.BindingReason
import dev.zacsweers.metro.idea.graph.KaGraphValidationResult
import dev.zacsweers.metro.idea.model.BindingIndex
import dev.zacsweers.metro.idea.model.GraphContext
import dev.zacsweers.metro.idea.model.KaBinding
import dev.zacsweers.metro.idea.model.KaTypeKey
import java.nio.file.Path
import kotlin.io.path.readLines
import kotlin.io.path.readText
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.kotlin.name.StandardClassIds
import org.jetbrains.kotlin.psi.KtNamedDeclaration

internal data class ParityCase(
  val fixtureName: String,
  val graphPath: List<String>,
  val metadataReport: String? = null,
  val populatedReport: String? = null,
  val validatedReport: String? = null,
  val deferredReport: String? = null,
  val diagnosticReport: String? = null,
  val sourceModule: String? = null,
  val sourceFile: String? = null,
  val withLibrary: Boolean = false,
  val metroOptions: Map<String, String> = emptyMap(),
  val explanationReport: String? = metadataReport,
  val explanationKeys: Set<String> = emptySet(),
  val explanationRejections: Set<BindingReason> = emptySet(),
)

internal data class ValidationContract(
  val graphPath: List<String>,
  val roots: List<RootContract>? = null,
  val populatedKeys: List<String>? = null,
  val bindings: List<BindingContract>? = null,
  val validatedKeys: List<String>? = null,
  val deferredKeys: Set<String>? = null,
  val diagnostics: List<DiagnosticContract>,
) {
  companion object

  fun assertMatches(actual: ValidationContract, caseName: String) {
    assertEquals(graphPath, actual.graphPath, "$caseName graph path")
    roots?.let { assertEquals(it, actual.roots, "$caseName roots") }
    assertEquals(diagnostics, actual.diagnostics, "$caseName diagnostics")
    bindings?.let { assertEquals(it, actual.bindings, "$caseName bindings") }
    populatedKeys?.let { assertEquals(it, actual.populatedKeys, "$caseName populated keys") }
    validatedKeys?.let { assertEquals(it, actual.validatedKeys, "$caseName validated keys") }
    deferredKeys?.let { assertEquals(it, actual.deferredKeys, "$caseName deferred keys") }
  }
}

internal data class RootContract(
  val key: String,
  val isDeferrable: Boolean,
  val hasDefault: Boolean,
)

internal data class BindingContract(
  val key: String,
  val declaration: String?,
  val scope: String?,
  val dependencies: List<DependencyContract>,
  val multibinding: MultibindingContract?,
)

internal data class DependencyContract(
  val key: String,
  val hasDefault: Boolean,
)

internal data class MultibindingContract(
  val type: String,
  val allowEmpty: Boolean,
  val sources: List<String>,
)

internal data class DiagnosticContract(val id: String, val title: String)

/**
 * Compares observed decisions while keeping frontend-specific candidate enumeration outside the
 * contract.
 */
internal data class ExplanationContract(
  val selected: Set<ExplanationSelection>,
  val rejected: Set<ExplanationRejection>,
)

internal data class ExplanationSelection(
  val key: String,
  val declaration: String?,
  val reason: BindingReason,
)

internal data class ExplanationRejection(val declaration: String, val reason: BindingReason)

internal class CompilerContractReader(
  private val root: Path = compilerDiagnosticDataRoot().resolve("ideaParity"),
  private val json: Json = Json,
) {
  private val reportsRoot = root.resolve("_reports")

  fun source(case: ParityCase): String {
    val lines = root.resolve("${case.fixtureName}.kt").readLines()
    val selected =
      if (case.sourceModule == null) {
        lines
      } else {
        selectModuleFile(lines, case.sourceModule, case.sourceFile)
      }
    return selected.joinToString("\n").stripDiagnosticMarkup().trim()
  }

  fun contract(case: ParityCase): ValidationContract {
    val metadata = case.metadataReport?.let { readMetadata(it) }
    // Child reports key the parent dependency by its generated graph class. Map that key to
    // the source graph while preserving the full IDs of generated multibinding elements.
    // Nested extension impls are named Root.Impl.<Child>Impl, so walk the chain root-first.
    val implKeyMap = generatedGraphKeys(case.graphPath)
    return ValidationContract(
      graphPath = case.graphPath,
      roots = metadata?.roots,
      populatedKeys = case.populatedReport?.let { readKeys(it, implKeyMap, sort = true) },
      bindings = metadata?.bindings,
      validatedKeys = case.validatedReport?.let { readKeys(it, implKeyMap, sort = false) },
      deferredKeys = case.deferredReport?.let { readKeys(it, implKeyMap, sort = true).toSet() },
      diagnostics = case.diagnosticReport?.let(::readDiagnostics).orEmpty(),
    )
  }

  fun explanations(case: ParityCase): ExplanationContract {
    val report =
      checkNotNull(case.explanationReport) { "${case.fixtureName} needs an explanation report" }
    val metadata = json.parseToJsonElement(reportsRoot.resolve(report).readText()).jsonObject
    val snapshots =
      metadata.getValue("bindingExplanations").jsonArray.map {
        json.decodeFromJsonElement<BindingExplanation>(it)
      }
    check(snapshots.isNotEmpty()) { "No compiler binding explanations in $report" }
    val expectedContext = case.graphPath.asReversed()
    val implKeyMap = generatedGraphKeys(case.graphPath)
    val contexts =
      snapshots
        .map { snapshot ->
          snapshot.context.label.split(" -> ").map { implKeyMap[it] ?: it }
        }
        .toSet()
    assertEquals(setOf(expectedContext), contexts, "$report explanation context")
    val candidates = snapshots.flatMap { it.candidates }
    val selected =
      candidates
        .filter { candidate ->
          candidate.status == BindingCandidateStatus.SELECTED &&
            normalizeRender(candidate.renderedKey) in case.explanationKeys
        }
        .mapTo(mutableSetOf()) { candidate ->
          ExplanationSelection(
            normalizeRender(candidate.renderedKey),
            candidate.declaration?.label?.substringAfterLast('.'),
            candidate.reason,
          )
        }
    assertEquals(
      case.explanationKeys,
      selected.map { it.key }.toSet(),
      "$report selected explanation coverage",
    )
    val rejected =
      candidates
        .filter { candidate ->
          candidate.status == BindingCandidateStatus.REJECTED &&
            candidate.reason in case.explanationRejections
        }
        .mapTo(mutableSetOf()) { candidate ->
          ExplanationRejection(
            checkNotNull(candidate.declaration).label.substringAfterLast('.'),
            candidate.reason,
          )
        }
    assertEquals(
      case.explanationRejections,
      rejected.map { it.reason }.toSet(),
      "$report rejected explanation coverage",
    )
    return ExplanationContract(selected, rejected)
  }

  private fun readMetadata(report: String): MetadataContract {
    val metadata = json.parseToJsonElement(reportsRoot.resolve(report).readText()).jsonObject
    val rootsObject = metadata["roots"]?.jsonObject
    val roots = buildList {
      for (root in rootsObject?.get("accessors")?.jsonArray?.objects().orEmpty()) {
        add(root.toRootContract())
      }
      for (root in rootsObject?.get("injectors")?.jsonArray?.objects().orEmpty()) {
        add(root.toRootContract())
      }
    }
      .sortedBy(RootContract::key)

    val rawBindings = metadata.getValue("bindings").jsonArray.objects().map(::RawCompilerBinding)
    val bindings =
      rawBindings
        .map { raw ->
          val multibinding = raw.multibinding
          BindingContract(
            key = normalizeRender(raw.key),
            declaration =
              raw.declaration.takeUnless {
                multibinding != null || raw.kind == "GraphExtension"
              },
            scope = raw.scope?.let(::normalizeRender),
            dependencies =
              raw.dependencies
                .map { dependency ->
                  DependencyContract(
                    key = normalizeRender(dependency.key),
                    hasDefault = dependency.hasDefault,
                  )
                }
                .sortedWith(dependencyComparator),
            multibinding =
              multibinding?.let {
                MultibindingContract(
                  type = it.type,
                  allowEmpty = it.allowEmpty,
                  sources = it.sources.sorted(),
                )
              },
          )
        }
        .sortedWith(bindingComparator)
    return MetadataContract(roots, bindings)
  }

  private fun readKeys(
    report: String,
    implKeyMap: Map<String, String>,
    sort: Boolean,
  ): List<String> {
    val keys =
      reportsRoot
        .resolve(report)
        .readLines()
        .filter(String::isNotBlank)
        .map { implKeyMap[it] ?: it }
        .distinct()
        .map(::normalizeRender)

    return if (sort) {
      keys.sorted()
    } else {
      keys
    }
  }

  private fun readDiagnostics(report: String): List<DiagnosticContract> {
    val lines = root.resolve(report).readLines()
    return buildList {
        var lineIndex = 0
        while (lineIndex < lines.size) {
          val line = lines[lineIndex]
          val match = DIAGNOSTIC_HEADER.matchEntire(line)
          if (match == null) {
            lineIndex++
            continue
          }
          val titleLines = mutableListOf(match.groupValues[2])
          lineIndex++
          while (lineIndex < lines.size && lines[lineIndex].isNotBlank()) {
            titleLines += lines[lineIndex].trim()
            lineIndex++
          }
          add(
            DiagnosticContract(
              id = "Metro/${match.groupValues[1]}",
              // Titles can embed annotation renders, so strip argument-name spelling differences
              // inside those spans only.
              title = normalizeTitle(titleLines.joinToString(" ")),
            ),
          )
        }
      }
      .sortedWith(diagnosticComparator)
  }
}

/** Reads the same request decisions used by editor navigation without sealing another graph. */
internal fun ideaExplanationContract(
  case: ParityCase,
  context: GraphContext,
  index: BindingIndex,
): ExplanationContract {
  val selected = mutableSetOf<ExplanationSelection>()
  val rejected = mutableSetOf<ExplanationRejection>()
  index.withResolutionSession { session ->
    val query = checkNotNull(session.queryContext(context))
    for (consumer in index.consumers) {
      if (!session.isConsumerInContext(consumer, query)) continue
      val explanation = index.explainBindings(session, consumer, query)
      for (candidate in explanation.candidates) {
        val binding = candidate.binding
        val key = normalizeRender(binding.typeKey.render(short = false))
        val declaration =
          binding.originClassId?.shortClassName?.asString()
            ?: (binding.pointer.element as? KtNamedDeclaration)?.name
        if (candidate.selected && key in case.explanationKeys) {
          selected += ExplanationSelection(key, declaration, candidate.reasonCode)
        }
        if (!candidate.selected && candidate.reasonCode in case.explanationRejections) {
          rejected += ExplanationRejection(checkNotNull(declaration), candidate.reasonCode)
        }
      }
    }
  }
  assertEquals(
    case.explanationKeys,
    selected.map { it.key }.toSet(),
    "${case.fixtureName} IDE explanation coverage",
  )
  return ExplanationContract(selected, rejected)
}

internal fun ValidationContract.Companion.fromIdea(
  context: GraphContext,
  index: BindingIndex,
  result: KaGraphValidationResult.Completed,
): ValidationContract {
  val rawBindings = mutableListOf<RawIdeaBinding>()
  result.bindings.forEach { key, binding -> rawBindings += RawIdeaBinding(key, binding) }

  val roots =
    index
      .accessorsFor(context.graph)
      .map { consumer ->
        RootContract(
          key = normalizeRender(consumer.contextKey.render(short = false)),
          isDeferrable = consumer.contextKey.isDeferrable,
          hasDefault = consumer.isOptional || consumer.contextKey.hasDefault,
        )
      }
      .sortedBy(RootContract::key)
  val bindings =
    rawBindings
      .map { raw ->
        val binding = raw.binding
        val multibinding = binding as? KaBinding.Multibinding
        val isMultibindingOrExtension = multibinding != null || binding is KaBinding.GraphExtension
        // A synthetic alias has no declaration. Its pointer is only a navigation target.
        val isSyntheticAlias = binding is KaBinding.Alias && binding.isSynthetic
        BindingContract(
          key = normalizeRender(raw.contextualKey),
          declaration =
            raw.declaration.takeUnless { isMultibindingOrExtension || isSyntheticAlias },
          scope = binding.scope?.render(short = false)?.let(::normalizeRender),
          dependencies =
            binding.dependencies
              .map { dependency ->
                DependencyContract(
                  key = normalizeRender(dependency.render(short = false)),
                  hasDefault = dependency.hasDefault,
                )
              }
              .sortedWith(dependencyComparator),
          multibinding =
            multibinding?.let {
              MultibindingContract(
                type =
                  if (it.typeKey.type.classId == StandardClassIds.Map) {
                    "MAP"
                  } else {
                    "SET"
                  },
                allowEmpty = it.allowEmpty,
                // Compare the encoded source keys verbatim, including the element IDs.
                sources = it.sourceBindings.map { source -> source.identity.encoded }.sorted(),
              )
            },
        )
      }
      .sortedWith(bindingComparator)
  val populatedKeys = rawBindings.map { normalizeRender(it.typeKey) }.sorted()
  val validatedKeys =
    result.topology?.sortedKeys?.map { key -> normalizeRender(key.render(short = false)) }
  val deferredKeys =
    result.topology?.deferredTypes?.mapTo(mutableSetOf()) { key ->
      normalizeRender(key.render(short = false))
    }
  return ValidationContract(
    graphPath = context.chain.mapNotNull { it.classId?.asFqNameString() },
    roots = roots,
    populatedKeys = populatedKeys,
    bindings = bindings,
    validatedKeys = validatedKeys,
    deferredKeys = deferredKeys,
    diagnostics =
      result.diagnostics
        .map { diagnostic ->
          DiagnosticContract(
            id = diagnostic.id.fullId,
            title = normalizeTitle(diagnostic.diagnostic.title.toString()),
          )
        }
        .sortedWith(diagnosticComparator),
  )
}

private data class MetadataContract(
  val roots: List<RootContract>,
  val bindings: List<BindingContract>,
)

private data class RawDependency(
  val key: String,
  val hasDefault: Boolean,
)

private data class RawMultibinding(
  val type: String,
  val allowEmpty: Boolean,
  val sources: List<String>,
)

private class RawCompilerBinding(json: JsonObject) {
  val kind = json.getValue("bindingKind").jsonPrimitive.content
  val key = json.getValue("renderedKey").jsonPrimitive.content
  // IR reports the getter as the declaration. IDEA navigates to the property.
  val declaration =
    json["declaration"]?.jsonPrimitive?.contentOrNull?.removeSurrounding("<get-", ">")
  val scope = json["scope"]?.jsonPrimitive?.contentOrNull
  val dependencies =
    json.getValue("dependencies").jsonArray.objects().map { dependency ->
      RawDependency(
        key = dependency.getValue("renderedKey").jsonPrimitive.content,
        hasDefault = dependency.getValue("hasDefault").jsonPrimitive.boolean,
      )
    }
  val multibinding =
    json["multibinding"]?.jsonObject?.let { multibinding ->
      RawMultibinding(
        type = multibinding.getValue("type").jsonPrimitive.content,
        allowEmpty = multibinding.getValue("allowEmpty").jsonPrimitive.boolean,
        sources = multibinding.getValue("sources").jsonArray.map { it.jsonPrimitive.content },
      )
    }
}

private class RawIdeaBinding(val key: KaTypeKey, val binding: KaBinding) {
  val typeKey = key.render(short = false)
  val contextualKey = binding.contextualTypeKey.render(short = false)
  val declaration =
    binding.originClassId?.shortClassName?.asString()
      ?: (binding.pointer.element as? KtNamedDeclaration)?.name
}

/** Maps generated nested implementation names onto the source graph path used by the IDE. */
private fun generatedGraphKeys(graphPath: List<String>): Map<String, String> = buildMap {
  var implName = ""
  for ((index, graphFqName = value) in graphPath.asReversed().withIndex()) {
    implName =
      if (index == 0) "$graphFqName.Impl"
      else "$implName.${graphFqName.substringAfterLast('.')}Impl"
    put(implName, graphFqName)
  }
}

private fun JsonObject.toRootContract(): RootContract {
  val rawKey = getValue("renderedKey").jsonPrimitive.content
  return RootContract(
    key = normalizeRender(rawKey),
    isDeferrable = this["isDeferrable"]?.jsonPrimitive?.boolean ?: false,
    hasDefault = rawKey.endsWith(" = ..."),
  )
}

private fun JsonArray.objects(): List<JsonObject> = map { it.jsonObject }

private fun selectModuleFile(
  lines: List<String>,
  moduleName: String,
  fileName: String?,
): List<String> {
  var currentModule: String? = null
  var currentFile: String? = null
  val selected = mutableListOf<String>()
  for (line in lines) {
    MODULE_DIRECTIVE.matchEntire(line)?.let { match ->
      currentModule = match.groupValues[1]
      currentFile = null
      continue
    }
    FILE_DIRECTIVE.matchEntire(line)?.let { match ->
      currentFile = match.groupValues[1]
      continue
    }
    val moduleMatches = currentModule == moduleName
    val fileMatches = fileName == null || currentFile == fileName
    if (moduleMatches && fileMatches) selected += line
  }
  check(selected.isNotEmpty()) { "No source found for module '$moduleName', file '$fileName'" }
  return selected
}

private fun String.stripDiagnosticMarkup(): String =
  DIAGNOSTIC_MARKUP_OPEN.replace(this, "").replace("<!>", "")

private fun normalizeRender(value: String): String {
  val withoutArgumentNames = ANNOTATION_ARGUMENT_NAME.replace(value, "$1")
  return normalizeWhitespace(withoutArgumentNames.removeSuffix(" = ..."))
}

/**
 * Titles mix prose with annotation renders. Argument-name spelling is only stripped inside
 * annotation-looking spans so a genuine title divergence elsewhere still fails the comparison.
 */
private fun normalizeTitle(value: String): String {
  val stripped =
    ANNOTATION_SPAN.replace(value) { span -> ANNOTATION_ARGUMENT_NAME.replace(span.value, "$1") }
  return normalizeWhitespace(stripped)
}

private fun normalizeWhitespace(value: String): String = value.trim().replace(WHITESPACE, " ")

/** Loads a single-file extension fixture for tests that check IDE-specific behavior. */
internal fun extensionFixture(name: String): String =
  compilerDiagnosticDataRoot()
    .resolve("dependencygraph/extensions/$name.kt")
    .readText()
    .stripDiagnosticMarkup()

private fun compilerDiagnosticDataRoot(): Path {
  val testData =
    checkNotNull(System.getProperty("metroCompilerTestData.path")) {
      "Missing metroCompilerTestData.path test property"
    }
  return Path.of(testData).resolve("diagnostic")
}

private val bindingComparator = compareBy<BindingContract>({ it.key }, { it.declaration.orEmpty() })
private val dependencyComparator = compareBy<DependencyContract>({ it.key }, { it.hasDefault })
private val diagnosticComparator = compareBy<DiagnosticContract>({ it.id }, { it.title })
private val MODULE_DIRECTIVE = Regex("""// MODULE: ([^(]+).*$""")
private val FILE_DIRECTIVE = Regex("""// FILE: (.+)$""")
private val DIAGNOSTIC_MARKUP_OPEN = Regex("""<![^>]*!>""")
private val DIAGNOSTIC_HEADER = Regex(""".*\[Metro/([^]]+)] (.*)""")
private val ANNOTATION_ARGUMENT_NAME = Regex("""([,(]\s*)[A-Za-z_][A-Za-z0-9_]*\s*=\s*""")
private val ANNOTATION_SPAN = Regex("""@[A-Za-z0-9_.]+\([^)]*\)""")
private val WHITESPACE = Regex("""\s+""")
