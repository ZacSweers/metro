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
import dev.zacsweers.metro.compiler.ir.annotationsCompat
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.getOrCreateGraphImplClassShell
import dev.zacsweers.metro.compiler.ir.isAnnotatedWithAny
import dev.zacsweers.metro.compiler.ir.isBindingContainer
import dev.zacsweers.metro.compiler.ir.isCompanionObject
import dev.zacsweers.metro.compiler.ir.requireNestedClass
import dev.zacsweers.metro.compiler.tracing.TraceScope
import dev.zacsweers.metro.compiler.tracing.trace
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.util.addFakeOverrides
import org.jetbrains.kotlin.ir.util.isFakeOverride
import org.jetbrains.kotlin.ir.util.isLocal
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
  fun generate(module: IrModuleFragment): LocalDeclarations {
    val collector = ContributionCollector(context, contributionTransformer, this)
    val hintSources = mutableListOf<IrClass>()
    val candidates = mutableListOf<IrClass>()

    // Native, Wasm and JS hints need FIR declarations.
    // https://youtrack.jetbrains.com/issue/KT-75865
    val generateHints = options.generateContributionHints && !options.generateContributionHintsInFir

    // Return whether this class supplies bindings to its enclosing class.
    fun visitClass(declaration: IrClass): Boolean {
      // An enum or an injected class can still contain nested bindings. Visit the original
      // members before generating any new declarations in this class.
      var hasBindings = false
      for (member in declaration.declarations) {
        if (member is IrClass) {
          val nestedBindings = visitClass(member)
          if (nestedBindings) {
            hasBindings = true
          }
        } else if (!hasBindings && member.mayDeclareBinding()) {
          hasBindings = true
        }
      }

      val kind = declaration.kind
      val isEnum = kind == ClassKind.ENUM_CLASS || kind == ClassKind.ENUM_ENTRY
      if (isEnum || declaration.isLocal) {
        return false
      }

      log { "Reading ${declaration.kotlinFqName}" }
      trace("DefaultBindingMirror") { defaultBindingMirrorTransformer.visitClass(declaration) }
      val hasMembers = membersInjectorTransformer.collect(declaration)
      val hasConstructor = injectedClassTransformer.collect(declaration)
      val isAssisted = assistedFactoryTransformer.collect(declaration)
      val isGraph = declaration.isAnnotatedWithAny(metroSymbols.classIds.graphLikeAnnotations)
      val isContainer = declaration.isBindingContainer()
      collector.collect(declaration, isGraph, isContainer)

      if (
        generateHints &&
          declaration.isAnnotatedWithAny(metroSymbols.classIds.allContributesAnnotations)
      ) {
        hintSources += declaration
      }

      // Companion providers are generated with their owner. Contribution markers get
      // their binding functions only after all the local factories are available.
      if (declaration.isCompanionObject) {
        return hasBindings || isContainer
      }

      if (declaration.origin == Origins.MetroContributionClassDeclaration) {
        return false
      }

      val hasInjection = hasMembers || hasConstructor
      val needsContainer =
        when {
          isGraph || isContainer -> true
          !hasBindings -> false
          isAssisted || hasInjection -> collector.hasCandidate(declaration)
          else -> true
        }
      if (needsContainer) {
        candidates += declaration
      }

      return false
    }

    for (file in module.files) {
      for (declaration in file.declarations) {
        when (declaration) {
          is IrClass -> {
            val _ = visitClass(declaration)
          }

          is IrSimpleFunction if declaration.origin == Origins.ContributionHint -> {
            contributionHintIrTransformer.value.visitFunction(declaration)
          }
        }
      }
    }

    // An assisted factory can target a later constructor. A contribution can use either factory.
    val injectors = trace("MembersInjector") { membersInjectorTransformer.generate() }
    val factories = trace("InjectedClass") { injectedClassTransformer.generate() }
    val assisted = trace("AssistedFactory") { assistedFactoryTransformer.generate() }
    val generated = trace("Generate contributions") { collector.generate() }
    val roots = trace("Prepare graph declarations") { collector.graphs.mapNotNull(::prepareGraph) }

    for (declaration in hintSources) {
      trace("ContributionHint") { contributionHintIrTransformer.value.visitClass(declaration) }
    }

    val containers =
      trace("Generate binding containers") {
        candidates.addAll(generated)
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

  // Only annotated members need a full binding lookup. A property can also carry
  // annotations on its accessors or backing field.
  private fun IrDeclaration.mayDeclareBinding(): Boolean {
    if (isFakeOverride) {
      return false
    }

    return when (this) {
      is IrSimpleFunction -> annotationsCompat().isNotEmpty()
      is IrProperty -> {
        val annotatedProperty =
          annotationsCompat().isNotEmpty() || !backingField?.annotationsCompat().isNullOrEmpty()
        val annotatedAccessor =
          !getter?.annotationsCompat().isNullOrEmpty() ||
            !setter?.annotationsCompat().isNullOrEmpty()
        annotatedProperty || annotatedAccessor
      }
      else -> false
    }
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
