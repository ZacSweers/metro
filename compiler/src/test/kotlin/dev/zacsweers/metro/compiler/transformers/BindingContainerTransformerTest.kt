// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.transformers

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.ExampleGraph
import dev.zacsweers.metro.compiler.MetroCompilerTest
import dev.zacsweers.metro.compiler.callProperty
import dev.zacsweers.metro.compiler.companionObjectClass
import dev.zacsweers.metro.compiler.createGraphWithNoArgs
import dev.zacsweers.metro.compiler.generatedImpl
import dev.zacsweers.metro.compiler.invokeCreateAs
import dev.zacsweers.metro.compiler.provideValueAs
import dev.zacsweers.metro.compiler.providesFactoryClass
import dev.zacsweers.metro.internal.Factory
import dev.zacsweers.metro.provider
import org.junit.Test

class BindingContainerTransformerTest : MetroCompilerTest() {

  @Test
  fun `a corrected upstream provider signature still compiles`() {
    val library =
      compile(
        source(
          """
          @BindingContainer
          class Bindings {
            @Provides private fun Int.label(): String = "item " + this
          }
          """
            .trimIndent(),
        ),
      )

    // The helper and the factory store the extension receiver in different positions.
    val result =
      compile(
        source(
          """
          @DependencyGraph(bindingContainers = [Bindings::class])
          interface ExampleGraph {
            val label: String

            @Provides fun value(): Int = 1
          }
          """
            .trimIndent(),
        ),
        previousCompilationResult = library,
        optionsBuilder = optionsBuilder.enableKlibParamsCheck(true),
      )

    val graph = result.ExampleGraph.generatedImpl().createGraphWithNoArgs()
    assertThat(graph.callProperty<String>("label")).isEqualTo("item 1")
  }

  @Test
  fun `simple function provider`() {
    val result =
      compile(
        source(
          """
          @DependencyGraph
          interface ExampleGraph {
            @Provides
            fun provideValue(): String = "Hello, world!"
          }
          """
            .trimIndent(),
        ),
      )

    val graph = result.ExampleGraph.generatedImpl().createGraphWithNoArgs()
    val providesFactoryClass = result.ExampleGraph.providesFactoryClass()
    // Exercise calling the static provideValue function directly
    val providedValue = providesFactoryClass.provideValueAs<String>("provideValue", graph)
    assertThat(providedValue).isEqualTo("Hello, world!")

    // Exercise calling the create + invoke() functions
    val providesFactory = providesFactoryClass.invokeCreateAs<Factory<String>>(graph)
    assertThat(providesFactory()).isEqualTo("Hello, world!")
  }

  @Test
  fun `simple property provider`() {
    val result =
      compile(
        source(
          """
          @DependencyGraph
          interface ExampleGraph {
            @Provides
            val value: String get() = "Hello, world!"
          }
          """
            .trimIndent(),
        ),
      )

    val graph = result.ExampleGraph.generatedImpl().createGraphWithNoArgs()
    val providesFactoryClass = result.ExampleGraph.providesFactoryClass()
    // Exercise calling the static provideValue function directly
    val providedValue = providesFactoryClass.provideValueAs<String>("value", graph)
    assertThat(providedValue).isEqualTo("Hello, world!")

    // Exercise calling the create + invoke() functions
    val providesFactory = providesFactoryClass.invokeCreateAs<Factory<String>>(graph)
    assertThat(providesFactory()).isEqualTo("Hello, world!")
  }

  @Test
  fun `simple function provider in a companion object`() {
    val result =
      compile(
        source(
          """
          @DependencyGraph
          interface ExampleGraph {
            companion object {
              @Provides
              fun provideValue(): String = "Hello, world!"
            }
          }
          """
            .trimIndent(),
        ),
      )

    val providesFactoryClass = result.ExampleGraph.providesFactoryClass(companion = true)
    // These should be objects since they require no parameters
    assertThat(providesFactoryClass.kotlin.objectInstance).isNotNull()
    // Exercise calling the static provideValue function directly
    val providedValue = providesFactoryClass.provideValueAs<String>("provideValue")
    assertThat(providedValue).isEqualTo("Hello, world!")

    // Exercise calling the create + invoke() functions
    val providesFactory = providesFactoryClass.invokeCreateAs<Factory<String>>()
    assertThat(providesFactory()).isEqualTo("Hello, world!")
  }

  @Test
  fun `simple property provider in a companion object`() {
    val result =
      compile(
        source(
          """
          @DependencyGraph
          interface ExampleGraph {
            companion object {
              @Provides
              val value: String get() = "Hello, world!"
            }
          }
          """
            .trimIndent(),
        ),
      )

    val providesFactoryClass = result.ExampleGraph.providesFactoryClass(companion = true)
    // These should be objects since they require no parameters
    assertThat(providesFactoryClass.kotlin.objectInstance).isNotNull()
    // Exercise calling the static provideValue function directly
    val providedValue = providesFactoryClass.provideValueAs<String>("value")
    assertThat(providedValue).isEqualTo("Hello, world!")

    // Exercise calling the create + invoke() functions
    val providesFactory = providesFactoryClass.invokeCreateAs<Factory<String>>()
    assertThat(providesFactory()).isEqualTo("Hello, world!")
  }

  @Test
  fun `simple function provider with arguments`() {
    val result =
      compile(
        source(
          $$"""
          @DependencyGraph
          interface ExampleGraph {
            @Provides
            fun provideIntValue(): Int = 1

            @Provides
            fun provideStringValue(intValue: Int): String = "Hello, $intValue!"
          }
          """
            .trimIndent(),
        ),
      )

    val graph = result.ExampleGraph.generatedImpl().createGraphWithNoArgs()
    val providesFactoryClass = result.ExampleGraph.providesFactoryClass("provideStringValue")

    // Exercise calling the static provideValue function directly
    val providedValue = providesFactoryClass.provideValueAs<String>("provideStringValue", graph, 2)
    assertThat(providedValue).isEqualTo("Hello, 2!")

    // Exercise calling the create + invoke() functions
    val providesFactory =
      providesFactoryClass.invokeCreateAs<Factory<String>>(graph, provider { 2 })
    assertThat(providesFactory()).isEqualTo("Hello, 2!")
  }

  @Test
  fun `simple function provider in companion object with arguments`() {
    val result =
      compile(
        source(
          $$"""
          interface ExampleGraph {
            companion object {
              @Provides
              fun provideStringValue(intValue: Int): String = "Hello, $intValue!"
            }
          }
          """
            .trimIndent(),
        ),
      )

    val providesFactoryClass =
      result.ExampleGraph.companionObjectClass.providesFactoryClass("provideStringValue")

    // Exercise calling the static provideValue function directly
    val providedValue = providesFactoryClass.provideValueAs<String>("provideStringValue", 2)
    assertThat(providedValue).isEqualTo("Hello, 2!")

    // Exercise calling the create + invoke() functions
    val providesFactory = providesFactoryClass.invokeCreateAs<Factory<String>>(provider { 2 })
    assertThat(providesFactory()).isEqualTo("Hello, 2!")
  }

  @Test
  fun `simple function provider with multiple arguments`() {
    val result =
      compile(
        source(
          $$"""
          @DependencyGraph
          interface ExampleGraph {
            @Provides
            fun provideBooleanValue(): Boolean = false

            @Provides
            fun provideIntValue(): Int = 1

            @Provides
            fun provideStringValue(intValue: Int, booleanValue: Boolean): String = "Hello, $intValue! $booleanValue"
          }
          """
            .trimIndent(),
        ),
      )

    val graph = result.ExampleGraph.generatedImpl().createGraphWithNoArgs()
    val providesFactoryClass = result.ExampleGraph.providesFactoryClass("provideStringValue")

    // Exercise calling the static provideValue function directly
    val providedValue =
      providesFactoryClass.provideValueAs<String>("provideStringValue", graph, 2, true)
    assertThat(providedValue).isEqualTo("Hello, 2! true")

    // Exercise calling the create + invoke() functions
    val providesFactory =
      providesFactoryClass.invokeCreateAs<Factory<String>>(graph, provider { 2 }, provider { true })
    assertThat(providesFactory()).isEqualTo("Hello, 2! true")
  }

  @Test
  fun `simple function provider with multiple arguments of the same type key`() {
    val result =
      compile(
        source(
          $$"""
          @DependencyGraph
          interface ExampleGraph {
            @Provides
            fun provideIntValue(): Int = 1

            @Provides
            fun provideStringValue(
              intValue: Int,
              intValue2: Int
            ): String = "Hello, $intValue - $intValue2!"
          }
          """
            .trimIndent(),
        ),
      )

    val graph = result.ExampleGraph.generatedImpl().createGraphWithNoArgs()
    val providesFactoryClass = result.ExampleGraph.providesFactoryClass("provideStringValue")

    // Exercise calling the static provideValue function directly
    val providedValue =
      providesFactoryClass.provideValueAs<String>("provideStringValue", graph, 2, 3)
    assertThat(providedValue).isEqualTo("Hello, 2 - 3!")

    // Exercise calling the create + invoke() functions
    val providesFactory =
      providesFactoryClass.invokeCreateAs<Factory<String>>(graph, provider { 2 })
    assertThat(providesFactory()).isEqualTo("Hello, 2 - 2!")
  }

  @Test
  fun `simple function provider with multiple arguments of the same type with different qualifiers`() {
    val result =
      compile(
        source(
          $$"""
          @DependencyGraph
          interface ExampleGraph {
            @Provides
            fun provideIntValue(): Int = 1

            @Named("int2")
            @Provides
            fun provideIntValue2(): Int = 1

            @Provides
            fun provideStringValue(
              intValue: Int,
              @Named("int2") intValue2: Int
            ): String = "Hello, $intValue - $intValue2!"
          }
          """
            .trimIndent(),
        ),
      )

    val graph = result.ExampleGraph.generatedImpl().createGraphWithNoArgs()
    val providesFactoryClass = result.ExampleGraph.providesFactoryClass("provideStringValue")

    // Exercise calling the static provideValue function directly
    val providedValue =
      providesFactoryClass.provideValueAs<String>("provideStringValue", graph, 2, 3)
    assertThat(providedValue).isEqualTo("Hello, 2 - 3!")

    // Exercise calling the create + invoke() functions
    val providesFactory =
      providesFactoryClass.invokeCreateAs<Factory<String>>(graph, provider { 2 }, provider { 3 })
    assertThat(providesFactory()).isEqualTo("Hello, 2 - 3!")
  }

  @Test
  fun `function provider with an extension receiver`() {
    val result =
      compile(
        source(
          """
          @DependencyGraph
          interface ExampleGraph {
            @Provides
            private fun String.provideValue(): Int = length
          }
          """
            .trimIndent(),
        ),
      )

    val graph = result.ExampleGraph.generatedImpl().createGraphWithNoArgs()
    val providesFactoryClass = result.ExampleGraph.providesFactoryClass("provideValue")

    // The receiver follows the graph instance
    val providedValue = providesFactoryClass.provideValueAs<Int>("provideValue", graph, "Hello")
    assertThat(providedValue).isEqualTo(5)
  }
}
