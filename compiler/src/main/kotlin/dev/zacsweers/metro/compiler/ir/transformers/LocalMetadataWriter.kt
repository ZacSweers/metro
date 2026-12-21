// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.compiler.ir.BindingContainer
import dev.zacsweers.metro.compiler.ir.ClassFactory
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.LocalDeclarationIndex
import dev.zacsweers.metro.compiler.ir.MemberInjectClass
import dev.zacsweers.metro.compiler.ir.createMetroMetadata
import dev.zacsweers.metro.compiler.ir.metroMetadata
import dev.zacsweers.metro.compiler.ir.toProto
import dev.zacsweers.metro.compiler.proto.InjectedClassProto
import dev.zacsweers.metro.compiler.proto.SignatureCarrier
import org.jetbrains.kotlin.ir.declarations.IrClass

/**
 * A class can own a constructor factory, a members injector and providers. Register their metadata
 * together. Graph implementations publish their own metadata later, once their bindings are known.
 */
context(context: IrMetroContext)
internal fun LocalDeclarationIndex.writeMetadata(emptyGraphs: Map<IrClass, BindingContainer>) {
  val declarations = buildSet {
    addAll(injectors.keys)
    addAll(factories.keys)
    addAll(assistedFactories.keys)
    addAll(containers.keys)
    addAll(emptyGraphs.keys)
  }

  for (declaration in declarations) {
    val container = containers[declaration] ?: emptyGraphs[declaration]
    declaration.metroMetadata =
      createMetroMetadata(
        injected_class = injectedClassProto(factories[declaration], injectors[declaration]),
        assisted_factory_impl = assistedFactories[declaration]?.metadata,
        dependency_graph =
          container?.toProto(
            generateClassesInIr = context.options.generateClassesInIr,
            companionMode = context.options.companionMode,
          ),
      )
  }
}

context(metroContext: IrMetroContext)
private fun injectedClassProto(
  classFactory: ClassFactory?,
  memberInjectClass: MemberInjectClass?,
): InjectedClassProto? {
  if (classFactory == null && memberInjectClass == null) {
    return null
  }

  return InjectedClassProto(
    factory_class_name = classFactory?.factoryClass?.name?.asString(),
    member_injections = memberInjectClass?.toProto(),
    signature_carrier =
      when (classFactory) {
        is ClassFactory.MetroFactory -> classFactory.signatureCarrier
        is ClassFactory.DaggerFactory,
        null -> SignatureCarrier.MIRROR_FUNCTION
      },
    companion_mode = metroContext.options.companionMode.toProto(),
  )
}
