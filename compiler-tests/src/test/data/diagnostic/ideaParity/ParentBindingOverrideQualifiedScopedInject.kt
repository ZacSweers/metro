// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// PARENT_BINDING_OVERRIDE_SEVERITY: ERROR

package parity.failures.parentoverridequalifiedscopedinject

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Qualifier
import dev.zacsweers.metro.SingleIn

// A qualified scoped @Inject class resolves requests with and without its qualifier. AppGraph owns
// the scope, so ChildGraph inherits both keys from it. ChildGraph overrides Foo's unqualified key
// and Bar's qualified key. It requests Baz under both keys and declares neither, so Baz isn't an
// override.

@Qualifier annotation class Chosen

@Chosen @SingleIn(AppScope::class) @Inject open class Foo

@Inject class ChildFoo : Foo()

@Chosen @SingleIn(AppScope::class) @Inject open class Bar

@Inject class ChildBar : Bar()

@Chosen @SingleIn(AppScope::class) @Inject class Baz

@GraphExtension
interface ChildGraph {
  val foo: Foo
  @Chosen val bar: Bar
  val baz: Baz
  @Chosen val chosenBaz: Baz

  @Binds <!PARENT_BINDING_OVERRIDE_ERROR!>val ChildFoo.bindFoo: Foo<!>

  @Chosen @Binds <!PARENT_BINDING_OVERRIDE_ERROR!>val ChildBar.bindBar: Bar<!>

  @GraphExtension.Factory
  interface Factory {
    fun create(): ChildGraph
  }
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  fun childGraphFactory(): ChildGraph.Factory
}

// METRO_JVM_ONLY
