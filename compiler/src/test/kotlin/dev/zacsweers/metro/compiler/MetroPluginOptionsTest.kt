// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import java.lang.reflect.Modifier
import org.jetbrains.kotlin.name.ClassId
import org.junit.Test

class MetroPluginOptionsTest : MetroCompilerTest() {
  @Test
  fun `configuring one builder leaves the next builder at its defaults`() {
    val configured = optionsBuilder.enabled(false)
    val defaults = optionsBuilder

    assertThat(configured.enabled).isFalse()
    assertThat(defaults.enabled).isTrue()
  }

  @Test
  fun `a debug override only affects the current compilation`() {
    val builder = optionsBuilder.debug(false)
    val first = builder.prepareCompilation(debug = true)
    val second = builder.prepareCompilation()

    assertThat(first.pluginOptions.single { it.optionName == "debug" }.optionValue)
      .isEqualTo("true")
    assertThat(second.pluginOptions.single { it.optionName == "debug" }.optionValue)
      .isEqualTo("false")
  }

  @Test
  fun `custom annotations share one argument and stay local to their builder`() {
    val builder =
      optionsBuilder.customQualifierAnnotations(
        setOf(ClassId.fromString("test/First"), ClassId.fromString("test/Second")),
      )

    val configured = builder.prepareCompilation()
    val defaults = optionsBuilder.prepareCompilation()

    assertThat(configured.pluginOptions.single { it.optionName == "custom-qualifier" }.optionValue)
      .isEqualTo("test/First:test/Second")
    assertThat(defaults.pluginOptions.map { it.optionName }).doesNotContain("custom-qualifier")
  }

  @Test
  fun `an explicit empty function injection override sends an empty argument`() {
    val builder = optionsBuilder.apply { functionInjectAnnotationsOverride = emptySet() }
    val arguments = builder.prepareCompilation().pluginOptions

    assertThat(
        arguments.single { it.optionName == "function-inject-annotations-override" }.optionValue,
      )
      .isEmpty()
  }

  @Test
  fun `each diagnostic level gets its own argument`() {
    val builder = optionsBuilder.apply {
      diagnosticLevels["SUGGEST_CLASS_INJECTION"] = MetroOptions.DiagnosticSeverity.ERROR
      diagnosticLevels["MAP_KEY_WITHOUT_INTO_MAP"] = MetroOptions.DiagnosticSeverity.WARN
    }

    val levels =
      builder
        .prepareCompilation()
        .pluginOptions
        .filter { it.optionName == "diagnostic-level" }
        .map { it.optionValue }

    assertThat(levels)
      .containsExactly("SUGGEST_CLASS_INJECTION:error", "MAP_KEY_WITHOUT_INTO_MAP:warning")
  }

  @Test
  fun `the compiler receives the original limits and explicit factor`() {
    val builder = optionsBuilder.apply {
      functionChunkingFactor = 0.5f
      statementsPerInitFun = 10
      multibindingChunkSize = 12
      multibindingGetterThreshold = 14
    }

    val arguments =
      builder.prepareCompilation().pluginOptions.associate {
        it.optionName to it.optionValue
      }

    assertThat(arguments).containsEntry("function-chunking-factor", "0.5")
    assertThat(arguments).containsEntry("statements-per-init-fun", "10")
    assertThat(arguments).containsEntry("multibinding-chunk-size", "12")
    assertThat(arguments).containsEntry("multibinding-getter-threshold", "14")
  }

  @Test
  fun `only an explicit inline binding size is sent to the compiler`() {
    val builder = optionsBuilder.apply { functionChunkingFactor = 0.5f }
    val defaults = builder.prepareCompilation().pluginOptions
    assertThat(defaults.map { it.optionName }).doesNotContain("max-inline-binding-size")

    builder.maxInlineBindingSize = 768
    val configured = builder.prepareCompilation().pluginOptions
    assertThat(configured.single { it.optionName == "max-inline-binding-size" }.optionValue)
      .isEqualTo("768")
  }

  @Test
  fun `deferred JVM allocation applies only to the selected compilation`() {
    val builder = optionsBuilder.apply { applyRawOption("defer-jvm-allocation", "true") }
    val configured = builder.prepareCompilation().pluginOptions
    val defaults = optionsBuilder.prepareCompilation().pluginOptions

    assertThat(configured.single { it.optionName == "defer-jvm-allocation" }.optionValue)
      .isEqualTo("true")
    assertThat(defaults.single { it.optionName == "defer-jvm-allocation" }.optionValue)
      .isEqualTo("false")
  }

  @Test
  fun `the cache option alone emits a volatile scoped value field`() {
    compile(
      source(
        """
        @Inject @SingleIn(AppScope::class) class ExampleClass

        @DependencyGraph(AppScope::class)
        interface ExampleGraph {
          val value: ExampleClass
        }
        """
          .trimIndent(),
      ),
      optionsBuilder = optionsBuilder.apply { cacheJvmScopedValues = true },
    ) {
      val value = ExampleGraph.generatedImpl().declaredFields.single { it.type == ExampleClass }
      assertThat(Modifier.isVolatile(value.modifiers)).isTrue()
    }
  }

  @Test
  fun `only the selected compilation requests JVM scoped value caching`() {
    val builder = optionsBuilder.apply { applyRawOption("cache-jvm-scoped-values", "true") }
    val configured = builder.build().toBuilder().prepareCompilation().pluginOptions
    val defaults = optionsBuilder.prepareCompilation().pluginOptions

    assertThat(configured.single { it.optionName == "cache-jvm-scoped-values" }.optionValue)
      .isEqualTo("true")
    assertThat(defaults.map { it.optionName }).doesNotContain("cache-jvm-scoped-values")
  }

  @Test
  fun `the compiler chooses the default factor when tracing is enabled`() {
    val builder = optionsBuilder.apply { enableRuntimeTracing = true }
    val arguments = builder.prepareCompilation().pluginOptions.map { it.optionName }

    assertThat(arguments).doesNotContain("function-chunking-factor")
  }
}
