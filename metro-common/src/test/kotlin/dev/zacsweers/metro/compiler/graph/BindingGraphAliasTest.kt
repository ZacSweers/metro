// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph

import kotlin.test.assertSame
import org.junit.Test

class BindingGraphAliasTest {
  @Test
  fun tryPutUsesTheSuppliedAliasKey() {
    val stack = StringBindingStack("AppGraph")
    val graph =
      StringGraph(
        newBindingStack = { stack },
        newBindingStackEntry = { contextKey, _, _ -> StringBindingStack.Entry(contextKey) },
      )
    val existing = StringBinding(StringTypeKey("Implementation"))
    val target = StringBinding(StringTypeKey("Implementation"))
    val alias = StringTypeKey("Alias")
    graph.tryPut(existing, stack)

    graph.tryPut(target, stack, key = alias)

    assertSame(target, graph[alias])
    assertSame(existing, graph[existing.typeKey])
  }
}
