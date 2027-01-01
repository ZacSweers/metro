// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.compat.CompatContext
import org.jetbrains.kotlin.name.ClassId
import org.junit.Test

class CustomFunctionContributionTest : MetroCompilerTest() {
  private fun featureSetOptions(generateProviders: Boolean = false) = optionsBuilder.apply {
    enableTopLevelFunctionInjection = true
    contributesAsInject = true
    generateContributionProviders = generateProviders
    customContributesIntoSetAnnotations.add(ClassId.fromString("test/FeatureSet"))

    if (generateProviders) {
      generateClassesInIr = CompatContext.create(kotlinVersion).supportsIrGeneratedClasses
      generateContributionHints = generateContributionHintsInFir
    }
  }

  @Test
  fun customSetCanIgnoreTheFunctionQualifier() {
    compile(
      source(
        """
        annotation class FeatureSet(val scope: kotlin.reflect.KClass<*>, val ignoreQualifier: Boolean)

        // The generated provider must leave this contribution unqualified.
        @Named("ignored") @FeatureSet(AppScope::class, ignoreQualifier = true)
        fun message(): String = "OK"

        @DependencyGraph(AppScope::class)
        interface Graph {
          val messages: Set<String>
        }
        """
          .trimIndent(),
      ),
      optionsBuilder = featureSetOptions(generateProviders = true),
    )
  }

  @Test
  fun ignoringQualifierDistinguishesSetContributionsInTheSameScope() {
    compile(
      source(
        """
        annotation class FeatureSet(val scope: kotlin.reflect.KClass<*>, val ignoreQualifier: Boolean)

        @Named("feature")
        @ContributesIntoSet(AppScope::class)
        @FeatureSet(AppScope::class, ignoreQualifier = true)
        fun message(): String = "OK"

        @DependencyGraph(AppScope::class)
        interface Graph {
          @Named("feature") val named: Set<String>
          val unqualified: Set<String>
        }
        """
          .trimIndent(),
      ),
      optionsBuilder = featureSetOptions(generateProviders = true),
    )
  }

  @Test
  fun customSetAndKeyedMapStayIndependent() {
    compile(
      source(
        """
        @Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
        annotation class FeatureSet(val scope: kotlin.reflect.KClass<*>)

        @FeatureSet(AppScope::class)
        fun setOnly(): String = "set"

        @FeatureSet(AppScope::class)
        @StringKey("key")
        @ContributesIntoMap(AppScope::class)
        fun shared(): String = "both"

        @DependencyGraph(AppScope::class)
        interface Graph {
          val features: Set<String>
          val byName: Map<String, String>
        }

        fun result(): Pair<Set<String>, Map<String, String>> {
          val graph = createGraph<Graph>()
          return graph.features to graph.byName
        }
        """
          .trimIndent(),
        fileNameWithoutExtension = "Example",
      ),
      optionsBuilder = featureSetOptions(),
    ) {
      val result = classLoader.loadClass("test.ExampleKt").getMethod("result").invoke(null)
      assertThat(result).isEqualTo(setOf("set", "both") to mapOf("key" to "both"))
    }
  }

  @Test
  fun injectWrapperWithoutConfiguringTheLibrarySetAnnotation() {
    val library =
      compile(
        source(
          """
          annotation class FeatureSet(val scope: kotlin.reflect.KClass<*>)

          @FeatureSet(AppScope::class)
          fun message(): String = "OK"

          fun message(value: Int): String = value.toString()
          """
            .trimIndent(),
        ),
        optionsBuilder = featureSetOptions(),
      )

    compile(
      source(
        """
        @DependencyGraph interface Graph {
          val message: Message
        }

        fun result(): String = createGraph<Graph>().message()
        """
          .trimIndent(),
      ),
      previousCompilationResult = library,
    ) {
      assertThat(classLoader.loadClass("test.GraphKt").getMethod("result").invoke(null))
        .isEqualTo("OK")
    }
  }
}
