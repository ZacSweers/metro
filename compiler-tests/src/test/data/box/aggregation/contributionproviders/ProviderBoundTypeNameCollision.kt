// MIN_COMPILER_VERSION: 2.3.20
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

// MODULE: lib
// FILE: Base.kt
package com.mecharip.base

interface Foo {
  fun foo()
}

// FILE: Shared.kt
package com.mecharip.sharedkit

interface Foo : com.mecharip.base.Foo {
  fun bar()
}

// FILE: Impl.kt
import com.mecharip.base.Foo as BaseFoo
import com.mecharip.sharedkit.Foo as SharedFoo

class OtherScope

// Reverse the order in the second container. Each priority belongs to its bound type.
@Inject
@ContributesBinding(AppScope::class, binding<SharedFoo>(), priority = 10)
@ContributesBinding(AppScope::class, binding<BaseFoo>(), priority = 5)
@ContributesBinding(OtherScope::class, binding<BaseFoo>(), priority = 5)
@ContributesBinding(OtherScope::class, binding<SharedFoo>(), priority = 10)
class FooImpl : SharedFoo {
  override fun foo() {}
  override fun bar() {}
}

// MODULE: main(lib)
// FILE: Graph.kt
import com.mecharip.base.Foo as BaseFoo
import com.mecharip.sharedkit.Foo as SharedFoo

@Inject
@ContributesBinding(AppScope::class, binding<BaseFoo>(), priority = 4)
@ContributesBinding(OtherScope::class, binding<BaseFoo>(), priority = 4)
class DefaultFoo : BaseFoo {
  override fun foo() {}
}

@Inject
@ContributesBinding(AppScope::class, binding<SharedFoo>(), priority = 9)
@ContributesBinding(OtherScope::class, binding<SharedFoo>(), priority = 9)
class DefaultSharedFoo : SharedFoo {
  override fun foo() {}
  override fun bar() {}
}

interface Services {
  val base: BaseFoo
  val shared: SharedFoo
}

@DependencyGraph(AppScope::class)
interface AppGraph : Services

@DependencyGraph(OtherScope::class)
interface OtherGraph : Services

fun box(): String {
  for (graph in listOf(createGraph<AppGraph>(), createGraph<OtherGraph>())) {
    assertIs<FooImpl>(graph.base)
    assertIs<FooImpl>(graph.shared)
  }
  return "OK"
}
