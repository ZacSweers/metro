// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.tracing

import dev.zacsweers.metro.compiler.MetroOptions
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class TraceContextTest {
  @Rule @JvmField val temporaryFolder = TemporaryFolder()

  @Test
  fun `sessions and fragments with the same module name each keep their trace`() {
    val directory = temporaryFolder.newFolder()
    val options = MetroOptions.buildOptions { traceDestination = directory.toPath() }
    TraceContext(options).use { context ->
      repeat(2) { checkNotNull(context.newFirDriverOrNull("<main>")) }
      context.close()
      repeat(2) { context.newIrDriver("<main>").close() }

      val traces = directory.listFiles().orEmpty().filter { it.extension == "perfetto-trace" }
      assertEquals(2, traces.count { it.name.startsWith("${context.id}-fir-main") })
      assertEquals(2, traces.count { it.name.startsWith("${context.id}-ir-main") })
    }
  }

  @Test
  fun `trace files share a version 7 UUID`() {
    TraceContext(MetroOptions()).use { context ->
      val id = context.id
      assertEquals(7, UUID.fromString(id).version())
      assertEquals(id, context.id)
    }
  }

  @Test
  fun `disabled tracing lets FIR skip event names`() {
    TraceContext(MetroOptions()).use { context ->
      assertNull(context.newFirDriverOrNull("main"))
    }
  }
}
