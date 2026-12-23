// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api

import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.StandardClassIds

/** Each sample declares a scope to select its external entry points. */
internal object SampleContributionProvider : ContributionProvider {
  private val string = TypeArgument.ClassType(StandardClassIds.String)
  private val int = TypeArgument.ClassType(StandardClassIds.Int)
  private val parameter = TypeArgument.GraphParameter(0)

  val hint =
    ContributionHint(
      ClassId.fromString("test/HintedEntryPoint"),
      ClassId.fromString("test/HintScope"),
    )

  override fun isHintedSupertype(
    hint: ContributionHint,
    hasAnnotation: (ClassId) -> Boolean,
  ): Boolean {
    return hint == this.hint && hasAnnotation(ClassId.fromString("test/ExternalEntryPoint"))
  }

  override fun getContributions(scopeClassId: ClassId): List<GraphContribution> {
    return when (scopeClassId.asString()) {
      "test/TypedScope" -> listOf(entryPoint(string))
      "test/ModuleScope" ->
        listOf(
          GraphContribution.BindingContainer(
            ClassId.fromString("test/Module"),
            originClassId = ClassId.fromString("test/Origin"),
          ),
        )
      "test/RawScope" -> listOf(entryPoint(string).copy(typeArguments = emptyList()))
      "test/MultipleTargetsScope" ->
        listOf(
          entryPoint(string),
          entryPoint(int).copy(classId = ClassId.fromString("test/OtherEntryPoint")),
        )
      "test/TypedListScope" -> listOf(entryPoint(listOfNullable(string.copy(isNullable = true))))
      "test/GraphParameterScope" -> listOf(entryPoint(parameter))
      "test/ChildScope" ->
        listOf(entryPoint(parameter).copy(targetGraph = ClassId.fromString("test/Child")))
      "test/NestedParameterScope" ->
        listOf(entryPoint(listOfNullable(parameter.copy(isNullable = true))))
      "test/ConflictingScope" -> listOf(entryPoint(string), entryPoint(int, "IntOrigin"))
      "test/DuplicateScope" -> listOf(entryPoint(string), entryPoint(string, "DuplicateOrigin"))
      "test/ReplacingScope" ->
        listOf(
          entryPoint(string),
          entryPoint(int, "IntOrigin").copy(replaces = listOf(ClassId.fromString("test/Origin"))),
        )

      else -> emptyList()
    }
  }

  private fun entryPoint(
    type: TypeArgument,
    origin: String = "Origin",
  ): GraphContribution.Supertype {
    return GraphContribution.Supertype(
      classId = ClassId.fromString("test/EntryPoint"),
      originClassId = ClassId.fromString("test/$origin"),
      typeArguments = listOf(type),
    )
  }

  private fun listOfNullable(element: TypeArgument): TypeArgument =
    TypeArgument.ClassType(StandardClassIds.List, listOf(element))
}
