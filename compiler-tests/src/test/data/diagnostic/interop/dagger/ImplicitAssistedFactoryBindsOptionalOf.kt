// RENDER_DIAGNOSTICS_FULL_TEXT
// ENABLE_DAGGER_INTEROP

// A @BindsOptionalOf member isn't an implicit assisted factory, even if it returns an
// @AssistedInject class. It gets the usual error for injecting an assisted type directly.

import dagger.BindsOptionalOf

@AssistedInject
class Clock(@Assisted val zone: String)

@DependencyGraph
interface AppGraph {
  @BindsOptionalOf fun clock(): <!INVALID_ASSISTED_BINDING!>Clock<!>
}
