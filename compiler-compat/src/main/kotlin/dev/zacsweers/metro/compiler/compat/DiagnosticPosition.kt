// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.compat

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
