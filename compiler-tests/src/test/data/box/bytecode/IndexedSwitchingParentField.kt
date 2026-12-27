// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0

// ENABLE_SWITCHING_PROVIDERS: true
// INDEXED_BINDING_CACHE: ALL
// INDEXED_BINDING_CACHE_THRESHOLD: 1
// CHECK_BYTECODE_TEXT
// FILE: Graph.kt

@Scope annotation class ChildScope

@Inject @SingleIn(AppScope::class) class Client
@Inject @SingleIn(AppScope::class) class Config
@Inject @SingleIn(ChildScope::class) class Session

@DependencyGraph(AppScope::class)
interface AppGraph {
  val client: Client
  val config: Config
  val child: ChildGraph
}

@GraphExtension(ChildScope::class)
interface ChildGraph {
  val client: Client
  val session: Session
}

// FILE: Test.kt

fun box(): String {
  val graph = createGraph<AppGraph>()
  val child = graph.child
  assertSame(graph.client, child.client)
  assertSame(graph.config, graph.config)
  assertSame(child.session, child.session)
  return "OK"
}

// The child reads Client from the parent. Each graph indexes its own local value.
// @AppGraph$Impl.class:
// 1 PUTFIELD AppGraph\$Impl\.clientProvider : Ldev/zacsweers/metro/Provider;
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get
// @AppGraph$Impl$ChildGraphImpl.class:
// 1 NEW dev/zacsweers/metro/internal/IndexedBindingCache
// 1 INVOKEVIRTUAL dev/zacsweers/metro/internal/IndexedBindingCache\.get
