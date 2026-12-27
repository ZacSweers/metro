// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

// ENABLE_SWITCHING_PROVIDERS: true
// METRO_JVM_ONLY
// ENABLE_DAGGER_INTEROP
// INDEXED_BINDING_CACHE: VALUE_ONLY
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

import java.util.Optional

@Inject @SingleIn(AppScope::class) class Client
@Inject class Member
@Inject class Target(val client: Optional<Client>) {
  @Inject lateinit var member: Member
}

@dagger.Module
interface Bindings {
  @dagger.BindsOptionalOf fun client(): Client
}

@DependencyGraph(AppScope::class, bindingContainers = [Bindings::class])
interface FactoryGraph {
  val target: Target
}

@DependencyGraph(AppScope::class, bindingContainers = [Bindings::class])
interface ProviderGraph {
  val client: Provider<Optional<Client>>
}

// FILE: Test.kt

fun box(): String {
  val factoryGraph = createGraph<FactoryGraph>()
  val first = factoryGraph.target
  val second = factoryGraph.target
  assertNotSame(first.member, second.member)
  assertSame(first.client.get(), second.client.get())

  val providerGraph = createGraph<ProviderGraph>()
  assertSame(providerGraph.client().get(), providerGraph.client().get())
  return "OK"
}

// Target's factory needs a provider of Optional<Client>. The wrapper reads Client directly.
// @FactoryGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get

// @ProviderGraph$Impl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// @ProviderGraph$Impl$SwitchingProvider.class:
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get
