// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.ir.GraphToProcess
import dev.zacsweers.metro.compiler.ir.IrContributionData
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.ModuleDiscovery
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.getOrCreateGraphImplClassShell
import dev.zacsweers.metro.compiler.ir.isBindingContainer
import dev.zacsweers.metro.compiler.ir.isCompanionObject
import dev.zacsweers.metro.compiler.ir.nestedClassOrNull
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.kotlinFqName

/** Generates local declarations before graph creation can resolve any scope's contributions. */
@Inject
@SingleIn(IrScope::class)
internal class LocalCodegen(
  private val context: IrMetroContext,
  private val contributionData: IrContributionData,
  private val contributionTransformer: ContributionIrTransformer,
  private val membersInjectorTransformer: MembersInjectorTransformer,
  private val injectedClassTransformer: InjectedClassTransformer,
  private val assistedFactoryTransformer: AssistedFactoryTransformer,
  private val bindingContainerTransformer: BindingContainerTransformer,
  private val contributionHintIrTransformer: Lazy<ContributionHintIrTransformer>,
  private val defaultBindingMirrorTransformer: DefaultBindingMirrorTransformer,
  traceScope: TraceScope,
) : IrMetroContext by context, TraceScope by traceScope {
  fun generate(discovery: ModuleDiscovery): List<GraphToProcess> {
    for (hint in discovery.hints) {
      contributionHintIrTransformer.value.visitFunction(hint)
    }

    val roots = mutableListOf<GraphToProcess>()
    for (declaration in discovery.classes) {
      generateClass(declaration, roots)
    }

    return roots
  }

  private fun generateClass(declaration: IrClass, roots: MutableList<GraphToProcess>) {
    log { "Reading ${declaration.kotlinFqName}" }

    // Populate DefaultBindingMirror for classes with @DefaultBinding (for cross-module use)
    trace("DefaultBindingMirror") { defaultBindingMirrorTransformer.visitClass(declaration) }

    // The contribution transformer opens its own "Visit" span for the class.
    contributionTransformer.processClass(declaration, contributionData)

    // Native/Wasm/JS compilation hint gen can't be done in IR
    // https://youtrack.jetbrains.com/issue/KT-75865
    val generateHints = options.generateContributionHints && !options.generateContributionHintsInFir
    if (generateHints) {
      trace("ContributionHint") { contributionHintIrTransformer.value.visitClass(declaration) }
    }
    val memberTransformed =
      trace("MembersInjector") { membersInjectorTransformer.visitClass(declaration) }
    val injectTransformed =
      trace("InjectedClass") { injectedClassTransformer.visitClass(declaration) }
    // Need to always run member and class inject both
    val injectionTransformed = memberTransformed || injectTransformed
    if (injectionTransformed && !declaration.isBindingContainer()) {
      return
    }
    if (trace("AssistedFactory") { assistedFactoryTransformer.visitClass(declaration) }) return

    if (!declaration.isCompanionObject) {
      // Companion objects are only processed in the context of their parent classes
      val container =
        trace("BindingContainer lookup ${declaration.name}") {
          bindingContainerTransformer.findContainer(declaration)
        }
      if (container != null && !container.isGraph) {
        return
      }
    }

    val dependencyGraphAnno =
      declaration.annotationsIn(metroSymbols.dependencyGraphAnnotations).singleOrNull() ?: return

    val graphImpl =
      if (declaration.origin == Origins.GeneratedGraphExtension) {
        // If it's a contributed graph, we process that directly while processing the parent. Do
        // nothing
        return
      } else {
        declaration.nestedClassOrNull(Origins.GraphImplClassDeclaration)
          ?: if (options.generateClassesInIr) {
            declaration.getOrCreateGraphImplClassShell()
          } else {
            reportCompilerBug(
              "Expected generated dependency graph for ${declaration.classIdOrFail}",
            )
          }
      }

    roots += GraphToProcess(declaration, dependencyGraphAnno, graphImpl)
  }
}
