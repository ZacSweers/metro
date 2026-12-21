// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import dev.zacsweers.metro.compiler.compat.CompatContext
import java.io.File
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.directives.FirDiagnosticsDirectives.FIR_DUMP
import org.opentest4j.AssertionFailedError
import org.opentest4j.FileInfo

/** Runs the diagnostic pipeline with FIR dumps enabled. */
open class AbstractFirDumpTest : AbstractDiagnosticTest() {
  override fun configure(builder: TestConfigurationBuilder) {
    super.configure(builder)
    builder.defaultDirectives { +FIR_DUMP }
  }

  override fun runTest(testDataFilePath: String) {
    try {
      super.runTest(testDataFilePath)
    } catch (failure: AssertionFailedError) {
      // FirDumpHandler compares its rendered text directly. Only recheck this fixture's FIR dump.
      val expected = failure.expected?.value as? FileInfo ?: throw failure
      val actual = failure.actual?.value as? String ?: throw failure
      val dump = File(testDataFilePath.removeSuffix(".kt") + ".fir.txt")
      if (
        File(expected.path) != dump.absoluteFile || !CompatContext.create().supportsSharedCompanions
      ) {
        throw failure
      }

      val normalized = normalizeGraphCompanions(actual)
      if (normalized == actual || normalized != expected.contents.decodeToString()) {
        throw failure
      }
    }
  }
}

// Kotlin renders shared companions before Metro's Impl. Match only adjacent generated siblings.
private fun normalizeGraphCompanions(dump: String): String {
  val lines = dump.split('\n').toMutableList()
  for (index in lines.indices) {
    val header = lines[index]
    if (!header.trimStart().startsWith("public final companion object Companion : ")) {
      continue
    }

    val firstMember = lines.getOrNull(index + 1) ?: continue
    if ("GraphFactoryInvokeFunctionMarker|" !in firstMember) {
      continue
    }

    val indent = header.takeWhile { it == ' ' }
    fun endOfClass(start: Int) =
      (start + 1 until lines.size).firstOrNull { lines[it] == "$indent}" }

    val companionEnd = endOfClass(index) ?: continue
    val impl = companionEnd + 2
    val implHeader = lines.getOrNull(impl) ?: continue
    if (
      !implHeader.startsWith("$indent@") ||
        "MetroImplMarker|() public final class Impl :" !in implHeader
    ) {
      continue
    }

    val implEnd = endOfClass(impl) ?: continue
    if (lines[companionEnd + 1] != "" || lines.getOrNull(implEnd + 1) != "") {
      continue
    }

    // Kotlin starts shared companions with Any before Metro adds the factory interface.
    lines[index] = header.replaceFirst(" : R|kotlin/Any|, ", " : ")

    // Move the companion and its trailing blank line after Impl.
    val siblings = lines.subList(index, implEnd + 2)
    java.util.Collections.rotate(siblings, index - impl)
  }

  return lines.joinToString("\n")
}
