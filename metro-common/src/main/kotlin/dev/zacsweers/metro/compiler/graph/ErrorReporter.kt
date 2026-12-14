// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph

import dev.zacsweers.metro.compiler.diagnostics.MetroDiagnostic
import dev.zacsweers.metro.compiler.diagnostics.render.DiagnosticRenderer
import dev.zacsweers.metro.compiler.diagnostics.render.RenderProfile

/** Receives each diagnostic as the graph discovers it. */
public interface ErrorReporter<
  Binding : BaseBinding<*, *, *>,
  BindingStack : BaseBindingStack<*, *, *, *, BindingStack>,
> {
  /** [relatedBindings] identifies the declarations involved in the diagnostic for navigation. */
  public fun report(
    diagnostic: MetroDiagnostic,
    stack: BindingStack,
    relatedBindings: List<Binding> = emptyList(),
  )

  public companion object {
    /** Default reporter that immediately throws on any error. Useful for tests. */
    public fun <
      Binding : BaseBinding<*, *, *>,
      BindingStack : BaseBindingStack<*, *, *, *, BindingStack>,
    > throwing(): ErrorReporter<Binding, BindingStack> =
      object : ErrorReporter<Binding, BindingStack> {
        private val renderer = DiagnosticRenderer(RenderProfile.PLAIN)

        override fun report(
          diagnostic: MetroDiagnostic,
          stack: BindingStack,
          relatedBindings: List<Binding>,
        ): Nothing = error(renderer.render(diagnostic))
      }
  }
}
