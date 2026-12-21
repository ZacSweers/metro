// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.ir.transformers.ExternalAssistedFactoryLoader
import dev.zacsweers.metro.compiler.ir.transformers.ExternalBindingContainerLoader
import dev.zacsweers.metro.compiler.ir.transformers.ExternalClassFactoryLoader
import dev.zacsweers.metro.compiler.ir.transformers.ExternalInjectorLoader
import dev.zacsweers.metro.compiler.ir.transformers.allMemberInjectors
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor

/**
 * Looks up the declarations produced by local generation. External declarations are loaded lazily,
 * so callers must stay on the main compiler thread.
 */
internal interface MetroDeclarations {
  fun findBindingContainer(declaration: IrClass): BindingContainer?

  fun providerFactoriesFor(parent: IrClass): List<Pair<IrTypeKey, ProviderFactory>>

  fun findClassFactory(
    declaration: IrClass,
    previouslyFoundConstructor: IrConstructor?,
    doNotErrorOnMissing: Boolean,
  ): ClassFactory?

  fun findInjector(declaration: IrClass): MemberInjectClass?

  fun findAllInjectorsFor(declaration: IrClass): List<MemberInjectClass>

  fun findAssistedFactoryImpl(declaration: IrClass): AssistedFactoryImpl
}

@Inject
@ContributesBinding(GraphProcessingScope::class)
@SingleIn(GraphProcessingScope::class)
internal class DeclarationCatalog(
  private val context: IrMetroContext,
  private val local: LocalDeclarationIndex,
  private val externalContainers: ExternalBindingContainerLoader,
  private val externalFactories: ExternalClassFactoryLoader,
  private val externalInjectors: ExternalInjectorLoader,
  private val externalAssistedFactories: ExternalAssistedFactoryLoader,
) : MetroDeclarations {

  override fun findBindingContainer(declaration: IrClass): BindingContainer? =
    if (declaration.isExternalParent) {
      externalContainers.load(declaration)
    } else {
      local.containers[declaration]
    }

  override fun providerFactoriesFor(parent: IrClass): List<Pair<IrTypeKey, ProviderFactory>> =
    findBindingContainer(parent)?.providerFactories.orEmpty().values.map { factory ->
      factory.typeKey to factory
    }

  override fun findClassFactory(
    declaration: IrClass,
    previouslyFoundConstructor: IrConstructor?,
    doNotErrorOnMissing: Boolean,
  ): ClassFactory? =
    if (declaration.isExternalParent) {
      externalFactories.load(declaration, previouslyFoundConstructor, doNotErrorOnMissing)
    } else {
      local.factories[declaration]
    }

  override fun findInjector(declaration: IrClass): MemberInjectClass? =
    if (declaration.isExternalParent) {
      externalInjectors.loadExternalInjector(declaration)
    } else {
      local.injectors[declaration]
    }

  override fun findAllInjectorsFor(declaration: IrClass): List<MemberInjectClass> =
    with(context) { declaration.allMemberInjectors(::findInjector) }

  override fun findAssistedFactoryImpl(declaration: IrClass): AssistedFactoryImpl =
    if (declaration.isExternalParent) {
      externalAssistedFactories.loadExternalImpl(declaration)
    } else {
      local.assistedFactories.getValue(declaration).implementation
    }
}
