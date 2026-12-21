// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.ir.GraphToProcess
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.LocalDeclarationIndex
import dev.zacsweers.metro.compiler.ir.LocalDeclarations
import dev.zacsweers.metro.compiler.ir.ModuleDiscovery
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.getOrCreateGraphImplClassShell
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.isBindingContainer
import dev.zacsweers.metro.compiler.ir.isCompanionObject
import dev.zacsweers.metro.compiler.ir.requireNestedClass
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.util.addFakeOverrides
import org.jetbrains.kotlin.ir.util.kotlinFqName

/** Generates local declarations before graph creation can resolve any scope's contributions. */
@Inject
@SingleIn(IrScope::class)
internal class LocalCodegen(
  private val context: IrMetroContext,
  private val contributionTransformer: ContributionIrTransformer,
  private val membersInjectorTransformer: MembersInjectorTransformer,
  private val injectedClassTransformer: InjectedClassTransformer,
  private val assistedFactoryTransformer: AssistedFactoryTransformer,
  private val bindingContainerTransformer: BindingContainerTransformer,
  private val contributionHintIrTransformer: Lazy<ContributionHintIrTransformer>,
  private val defaultBindingMirrorTransformer: DefaultBindingMirrorTransformer,
  traceScope: TraceScope,
) : IrMetroContext by context, TraceScope by traceScope {
  fun generate(discovery: ModuleDiscovery): LocalDeclarations {
    for (hint in discovery.hints) {
      contributionHintIrTransformer.value.visitFunction(hint)
    }

    val classes = discovery.classes
    // Binding inference can read a default declared later in the fragment.
    trace("DefaultBindingMirror") {
      for (declaration in classes) {
        log { "Reading ${declaration.kotlinFqName}" }
        defaultBindingMirrorTransformer.visitClass(declaration)
      }
    }

    val injectors = trace("MembersInjector") { membersInjectorTransformer.generate(classes) }
    val factories = trace("InjectedClass") { injectedClassTransformer.generate(classes) }
    val assisted = trace("AssistedFactory") { assistedFactoryTransformer.generate(classes) }

    val collector = ContributionCollector(context, contributionTransformer, this)
    trace("Generate contributions") { classes.forEach(collector::collect) }
    val roots = trace("Prepare graph declarations") { collector.graphs.mapNotNull(::prepareGraph) }

    // Native, Wasm and JS hints need FIR declarations.
    // https://youtrack.jetbrains.com/issue/KT-75865
    if (options.generateContributionHints && !options.generateContributionHintsInFir) {
      trace("ContributionHint") { classes.forEach(contributionHintIrTransformer.value::visitClass) }
    }

    val candidates = buildList {
      for (declaration in classes) {
        // Companion providers are included when generating their parent's container.
        if (declaration.isCompanionObject) {
          continue
        }

        val hasInjection = declaration in injectors || declaration in factories
        val standaloneInjection = hasInjection && !declaration.isBindingContainer()
        if (standaloneInjection || declaration in assisted) {
          if (!collector.hasCandidate(declaration)) {
            continue
          }
        }

        add(declaration)
      }

      addAll(collector.generatedContainers)
    }

    val containers =
      trace("Generate binding containers") {
        bindingContainerTransformer.generate(candidates)
      }
    val index =
      LocalDeclarationIndex(
        collector.finish(containers),
        injectors,
        factories,
        assisted,
        containers,
      )
    trace("Write local metadata") {
      index.writeMetadata(bindingContainerTransformer.emptyContributedGraphs)
    }

    return LocalDeclarations(index, roots)
  }

  private fun prepareGraph(declaration: IrClass): GraphToProcess? {
    // All contribution markers have bodies now. Update fake overrides once for each graph.
    declaration.addFakeOverrides(irTypeSystemContext)

    // Contributed graph extensions are implemented with their parent.
    if (declaration.isAnnotatedWithAny(metroSymbols.classIds.graphExtensionAnnotations)) {
      declaration.dumpToMetroLog()
      return null
    }

    val graphImpl =
      if (options.generateClassesInIr) {
        declaration.getOrCreateGraphImplClassShell()
      } else {
        declaration.requireNestedClass(Origins.GraphImplClassDeclaration)
      }
    graphImpl.addFakeOverrides(irTypeSystemContext)
    declaration.dumpToMetroLog()

    val annotation =
      declaration.annotationsIn(metroSymbols.dependencyGraphAnnotations).singleOrNull()
        ?: return null
    if (declaration.origin == Origins.GeneratedGraphExtension) {
      return null
    }

    return GraphToProcess(declaration, annotation, graphImpl)
  }
}
