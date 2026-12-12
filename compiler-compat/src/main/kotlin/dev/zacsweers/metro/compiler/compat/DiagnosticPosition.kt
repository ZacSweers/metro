// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

import org.jetbrains.kotlin.diagnostics.AbstractSourceElementPositioningStrategy
import org.jetbrains.kotlin.diagnostics.SourceElementPositioningStrategies

/** Kotlin 2.5.20 replaced source element positioning strategies with positioning kinds. */
public enum class DiagnosticPosition {
  ABSTRACT_MODIFIER,
  DECLARATION_RETURN_TYPE,
  DEFAULT,
  INLINE_FUN_MODIFIER,
  INNER_MODIFIER,
  MODALITY_MODIFIER,
  NAME_IDENTIFIER,
  OVERRIDE_MODIFIER,
  PARAMETER_VARARG_MODIFIER,
  TYPE_PARAMETERS_LIST,
  VAL_OR_VAR_NODE,
  VISIBILITY_MODIFIER,
}

public fun DiagnosticPosition.toPositioningStrategy(): AbstractSourceElementPositioningStrategy =
  when (this) {
    DiagnosticPosition.ABSTRACT_MODIFIER -> SourceElementPositioningStrategies.ABSTRACT_MODIFIER
    DiagnosticPosition.DECLARATION_RETURN_TYPE ->
      SourceElementPositioningStrategies.DECLARATION_RETURN_TYPE
    DiagnosticPosition.DEFAULT -> SourceElementPositioningStrategies.DEFAULT
    DiagnosticPosition.INLINE_FUN_MODIFIER -> SourceElementPositioningStrategies.INLINE_FUN_MODIFIER
    DiagnosticPosition.INNER_MODIFIER -> SourceElementPositioningStrategies.INNER_MODIFIER
    DiagnosticPosition.MODALITY_MODIFIER -> SourceElementPositioningStrategies.MODALITY_MODIFIER
    DiagnosticPosition.NAME_IDENTIFIER -> SourceElementPositioningStrategies.NAME_IDENTIFIER
    DiagnosticPosition.OVERRIDE_MODIFIER -> SourceElementPositioningStrategies.OVERRIDE_MODIFIER
    DiagnosticPosition.PARAMETER_VARARG_MODIFIER ->
      SourceElementPositioningStrategies.PARAMETER_VARARG_MODIFIER
    DiagnosticPosition.TYPE_PARAMETERS_LIST ->
      SourceElementPositioningStrategies.TYPE_PARAMETERS_LIST
    DiagnosticPosition.VAL_OR_VAR_NODE -> SourceElementPositioningStrategies.VAL_OR_VAR_NODE
    DiagnosticPosition.VISIBILITY_MODIFIER -> SourceElementPositioningStrategies.VISIBILITY_MODIFIER
  }
