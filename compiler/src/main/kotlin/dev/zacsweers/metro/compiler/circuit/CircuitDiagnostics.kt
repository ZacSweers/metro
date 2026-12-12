// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.circuit

import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.ABSTRACT_MODIFIER
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.INNER_MODIFIER
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.NAME_IDENTIFIER
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.TYPE_PARAMETERS_LIST
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.VISIBILITY_MODIFIER
import dev.zacsweers.metro.compiler.fir.error1Compat as error1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactoryToRendererMap
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.rendering.BaseDiagnosticRendererFactory
import org.jetbrains.kotlin.diagnostics.rendering.CommonRenderers.STRING
import org.jetbrains.kotlin.psi.KtElement

internal object CircuitDiagnostics : KtDiagnosticsContainer() {
  val CIRCUIT_INJECT_ERROR by error1<KtElement, String>(NAME_IDENTIFIER)
  val CIRCUIT_SERIALIZABLE_ERROR by error1<KtElement, String>(NAME_IDENTIFIER)
  val CIRCUIT_SERIALIZABLE_VISIBILITY_ERROR by error1<KtElement, String>(VISIBILITY_MODIFIER)
  val CIRCUIT_SERIALIZABLE_ABSTRACT_ERROR by error1<KtElement, String>(ABSTRACT_MODIFIER)
  val CIRCUIT_SERIALIZABLE_INNER_ERROR by error1<KtElement, String>(INNER_MODIFIER)
  val CIRCUIT_SERIALIZABLE_TYPE_PARAMETERS_ERROR by error1<KtElement, String>(TYPE_PARAMETERS_LIST)

  override fun getRendererFactory(): BaseDiagnosticRendererFactory = CircuitErrorMessages
}

private object CircuitErrorMessages : BaseDiagnosticRendererFactory() {
  override val MAP by
    KtDiagnosticFactoryToRendererMap("Circuit") { map ->
      map.put(CircuitDiagnostics.CIRCUIT_INJECT_ERROR, "{0}", STRING)
      map.put(CircuitDiagnostics.CIRCUIT_SERIALIZABLE_ERROR, "{0}", STRING)
      map.put(CircuitDiagnostics.CIRCUIT_SERIALIZABLE_VISIBILITY_ERROR, "{0}", STRING)
      map.put(CircuitDiagnostics.CIRCUIT_SERIALIZABLE_ABSTRACT_ERROR, "{0}", STRING)
      map.put(CircuitDiagnostics.CIRCUIT_SERIALIZABLE_INNER_ERROR, "{0}", STRING)
      map.put(CircuitDiagnostics.CIRCUIT_SERIALIZABLE_TYPE_PARAMETERS_ERROR, "{0}", STRING)
    }
}
