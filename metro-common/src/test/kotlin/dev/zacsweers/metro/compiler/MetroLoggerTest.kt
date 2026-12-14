// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import kotlin.test.Test

class MetroLoggerTest {
  @Test
  fun `independent binding stacks can share a logger`() {
    val lines = mutableListOf<String>()
    val logger = MetroLogger(MetroLogger.Type.BindingGraphConstruction, lines::add, tag = "graph")

    logger.log(indent = 2) { "child" }
    logger.log { "root" }
    logger.log(indent = 1) { "sibling" }

    assertThat(lines)
      .containsExactly("[graph]     child", "[graph] root", "[graph]   sibling")
      .inOrder()
  }
}
