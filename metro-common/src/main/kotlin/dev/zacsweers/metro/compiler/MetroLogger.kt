// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

public interface MetroLogger {
  public val type: Type

  public fun log(message: String) {
    log { message }
  }

  public fun log(indent: Int = 0, message: () -> String)

  public enum class Type {
    None,
    FirSupertypeGeneration,
    FirStatusTransformation,
    FirDeclarationGeneration,
    FirCheckers,
    GraphNodeConstruction,
    BindingGraphConstruction,
    CycleDetection,
    GraphImplCodeGen,
    GeneratedFactories,
  }

  public companion object {
    public operator fun invoke(
      type: Type,
      output: (String) -> Unit,
      tag: String? = null,
    ): MetroLogger {
      return MetroLoggerImpl(type, output, tag)
    }

    public val NONE: MetroLogger = NoOpMetroLogger
  }
}

private object NoOpMetroLogger : MetroLogger {
  override val type: MetroLogger.Type = MetroLogger.Type.None

  override fun log(indent: Int, message: () -> String) {
    // Do nothing
  }
}

internal class MetroLoggerImpl(
  override val type: MetroLogger.Type,
  val output: (String) -> Unit,
  private val tag: String? = null,
) : MetroLogger {
  override fun log(indent: Int, message: () -> String) {
    val fullMessage = buildString {
      tag?.let {
        append('[')
        append(it)
        append("] ")
      }
      append("  ".repeat(indent))
      append(message())
    }
    output(fullMessage)
  }
}
