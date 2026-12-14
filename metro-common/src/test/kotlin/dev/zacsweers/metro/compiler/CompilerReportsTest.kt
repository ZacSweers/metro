// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import java.util.concurrent.Executors
import kotlin.io.path.readLines
import kotlin.test.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class CompilerReportsTest {
  @Rule @JvmField val temporaryFolder = TemporaryFolder()

  @Test
  fun `concurrent sessions keep every row and a single header`() {
    val directory = temporaryFolder.newFolder().toPath()
    val reports = CompilerReportWriter(directory)
    val rows = (1..100).map { "row-$it" }

    val pool = Executors.newFixedThreadPool(4)
    try {
      val tasks = rows.map { row ->
        pool.submit { reports.append("results/items.csv", "\n$row", header = "name") }
      }
      tasks.forEach { it.get() }
    } finally {
      pool.shutdown()
    }

    val file = directory.resolve("results/items.csv")
    assertThat(directory.compilerReportFiles()).containsExactly(file)
    val lines = file.readLines()
    assertThat(lines.first()).isEqualTo("name")
    assertThat(lines.drop(1)).containsExactlyElementsIn(rows)
  }
}
