// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.compiler.ExtensionSupertypes
import dev.zacsweers.metro.compiler.api.GraphContribution
import dev.zacsweers.metro.compiler.boundError
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.makeNullable
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.isSubtypeOf
import org.jetbrains.kotlin.name.ClassId

/** Resolves each contribution against the graph as implemented at this call site. */
@AssistedInject
internal class IrExtensionContributions(
  context: IrMetroContext,
  @Assisted graph: IrSimpleType,
  @Assisted private val caller: IrDeclaration,
) : ExtensionSupertypes<IrType>(), IrMetroContext by context {
  private val parameters = graph.arguments

  init {
    // A contributed interface can extend the graph with different type arguments.
    val graphId = graph.rawType().classIdOrFail
    add(graphId, graph, graphId)
    addInheritedTypes(graph, graphId)
  }

  /** An intermediate interface can already supply a specialization of the same entry point. */
  fun addInheritedTypes(type: IrType, origin: ClassId) {
    val owner = type.rawType()
    val inherited = owner.supertypes()
    if (inherited.isEmpty()) {
      return
    }

    val remapper = owner.deepRemapperFor(type)
    for (existing in inherited) {
      add(existing.rawType().classIdOrFail, remapper.remapType(existing), origin)
    }
  }

  override fun identity(type: IrType): TypeIdentity = type.typeIdentity()

  override fun report(message: String) {
    reportCompat(caller, metroDiagnostics.DEPENDENCY_GRAPH_ERROR, message)
  }

  override fun describe(type: IrType): String = type.render(short = false)

  override val parameterCount: Int
    get() = parameters.size

  override fun parameter(index: Int): IrType? = parameters.getOrNull(index)?.typeOrNull

  override fun nullable(type: IrType): IrType = type.makeNullable()

  override fun classType(
    classId: ClassId,
    arguments: List<IrType>,
    source: GraphContribution,
  ): IrType? {
    val declaration =
      checkClass(source, classId, caller.lookupClass(classId)?.owner) { it.kind } ?: return null
    trackClassLookup(caller, declaration)

    if (!validArity(source, classId, declaration.typeParameters.size, arguments.size)) {
      return null
    }

    val remapper = typeRemapperFor(arguments, declaration)
    for ((index, parameter = value) in declaration.typeParameters.withIndex()) {
      for (bound in parameter.superTypes) {
        val expected = remapper.remapType(bound)
        if (!arguments[index].isSubtypeOf(expected, irTypeSystemContext)) {
          report(source.boundError(describe(arguments[index]), describe(expected)))
          return null
        }
      }
    }

    return declaration.typeWith(arguments)
  }
}
