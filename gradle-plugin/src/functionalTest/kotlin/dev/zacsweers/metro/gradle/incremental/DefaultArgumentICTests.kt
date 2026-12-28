// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle.incremental

import com.autonomousapps.kit.gradle.Dependency
import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.gradle.KmpTarget
import dev.zacsweers.metro.gradle.KotlinToolingVersion
import dev.zacsweers.metro.gradle.MetroProject
import dev.zacsweers.metro.gradle.getTestCompilerToolingVersion
import dev.zacsweers.metro.gradle.getTestOmitRedundantMirrorsOverride
import dev.zacsweers.metro.gradle.invokeMain
import org.junit.Test

class DefaultArgumentICTests :
  BaseIncrementalCompilationTest(KmpTarget.JVM, requiresMultiplatformIc = false) {

  @Test
  fun injectableClassReplacesDefaultArgument() {
    checkDefaultArgument(acrossModules = false)
  }

  @Test
  fun qualifiedInjectableClassReplacesDefaultArgument() {
    checkDefaultArgument(acrossModules = false, qualifier = """@Named("selected")""")
  }

  @Test
  fun injectableClassReplacesDefaultArgumentAcrossModules() {
    checkDefaultArgument(acrossModules = true)
  }

  @Test
  fun qualifiedInjectableClassReplacesDefaultArgumentAcrossModules() {
    checkDefaultArgument(acrossModules = true, qualifier = """@Named("selected")""")
  }

  @Test
  fun changingQualifierValueOnInjectableClassReplacesDefaultArgument() {
    checkDefaultArgument(
      acrossModules = false,
      qualifier = """@Named("selected")""",
      initialAnnotations = """@Named("other") @Inject""",
    )
  }

  @Test
  fun qualifiedDefaultTracksQualifierChangesAfterPrivateBodyEdit() {
    checkDefaultArgument(
      acrossModules = false,
      qualifier = """@Named("selected")""",
      initialAnnotations = """@Named("rejected") @Inject""",
      editPrivateBody = true,
    )
  }

  @Test
  fun addingBinaryRetainedQualifierToInjectableClassReplacesDefaultArgument() {
    checkDefaultArgument(
      acrossModules = false,
      qualifier = "@Selected",
      initialAnnotations = "@Inject",
      qualifierDeclaration =
        """
        @Qualifier
        @Retention(AnnotationRetention.BINARY)
        annotation class Selected
        """,
    )
  }

  @Test
  fun qualifiedObjectReplacesDefaultArgumentAcrossModules() {
    checkDefaultArgument(
      acrossModules = true,
      qualifier = """@Named("selected")""",
      objectBinding = true,
    )
  }

  @Test
  fun changingQualifierDefaultOnBindingRecompilesGraph() {
    checkQualifierDefault(
      binding = "@Env",
      request = """@Env("selected")""",
    )
  }

  @Test
  fun changingQualifierDefaultOnRequestRecompilesGraph() {
    checkQualifierDefault(
      binding = """@Env("selected")""",
      request = "@Env",
    )
  }

  @Test
  fun changingNestedQualifierDefaultRecompilesGraph() {
    checkQualifierDefault(
      binding = "@Env([Value()])",
      request = """@Env([Value("selected")])""",
      annotations =
        """
        annotation class Value(val name: String = "other")
        @Qualifier annotation class Env(val values: Array<Value>)
        """,
    )
  }

  @Test
  fun changingQualifierDefaultInDependencyRecompilesGraph() {
    checkQualifierDefault(
      binding = "@Env",
      request = """@Env("selected")""",
      acrossModules = true,
    )
  }

  private fun checkQualifierDefault(
    binding: String,
    request: String,
    annotations: String = """@Qualifier annotation class Env(val name: String = "other")""",
    acrossModules: Boolean = false,
  ) {
    checkDefaultArgument(
      acrossModules = acrossModules,
      qualifier = request,
      initialAnnotations = "$binding @Inject",
      qualifierWithDefault = annotations,
    )
  }

  private fun checkDefaultArgument(
    acrossModules: Boolean,
    qualifier: String = "",
    initialAnnotations: String = "",
    qualifierDeclaration: String = "",
    objectBinding: Boolean = false,
    editPrivateBody: Boolean = false,
    qualifierWithDefault: String? = null,
  ) {
    val declaration =
      if (objectBinding) {
        "object Service"
      } else {
        "class Service"
      }
    val fallback =
      if (objectBinding) {
        "Service"
      } else {
        "Service()"
      }
    val serviceBefore = "$initialAnnotations $declaration".trim()
    val serviceAfter =
      if (objectBinding) {
        "$qualifier $declaration"
      } else {
        "$qualifier @Inject $declaration"
      }
    val fixture =
      object :
        MetroProject(
          multiplatform = false,
          additionalGradleProperties =
            listOf("kotlin.build.report.output=file", "org.gradle.caching=false"),
        ) {
        private val service =
          source(
            if (editPrivateBody) {
              "$serviceBefore { private fun value() = 1 }"
            } else {
              serviceBefore
            },
            "Service",
          )
        private val consumer =
          source(
            """
            $qualifierDeclaration
            private var defaultUsed = false

            @Inject class Consumer($qualifier val service: Service = $fallback.also { defaultUsed = true }) {
              val usesDefault = defaultUsed
            }
            """,
            "Consumer",
          )

        private val graph =
          source(
            """
            @DependencyGraph interface AppGraph {
              val consumer: Consumer
            }

            fun main(): Boolean = createGraph<AppGraph>().consumer.usesDefault
            """,
          )

        private val producerSources = buildList {
          add(service)
          add(consumer)
          if (qualifierWithDefault != null) {
            add(source(qualifierWithDefault, "Env"))
          }
        }

        override fun buildGradleProject() = multiModuleProject {
          root {
            sources(graph)
            if (acrossModules) {
              dependencies(Dependency.implementation(":lib"))
            } else {
              sources(*producerSources.toTypedArray())
            }
          }
          if (acrossModules) {
            subproject("lib") { sources(producerSources) }
          }
        }
      }
    val project = fixture.gradleProject
    project.compileKotlin(task = ":compileKotlin")
    assertThat(project.invokeMain<Boolean>("test.AppGraphKt", target = null)).isTrue()

    val producer =
      if (acrossModules) {
        project.rootDir.resolve("lib")
      } else {
        project.rootDir
      }
    val fileName =
      if (qualifierWithDefault == null) {
        "Service.kt"
      } else {
        "Env.kt"
      }
    val file = producer.resolve("src/main/kotlin/test/$fileName")
    val reports = project.rootDir.resolve("build/reports/kotlin-build")

    fun recompile(usesDefault: Boolean, expectGraph: Boolean = true) {
      val previous = reports.listFiles().orEmpty().toSet()
      project.compileKotlin(task = ":compileKotlin")
      assertThat(project.invokeMain<Boolean>("test.AppGraphKt", target = null))
        .isEqualTo(usesDefault)

      val report = reports.listFiles().orEmpty().single { it !in previous }
      val compiled = compiledSourceNames(report, ":compileKotlin")
      if (expectGraph) {
        assertThat(compiled).contains("AppGraph.kt")
      } else {
        assertThat(compiled).containsExactly("Service.kt")
      }

      assertThat(report.readText()).doesNotContain("Non-incremental compilation will be performed")
      assertThat(report.readText()).doesNotContain("IC_FAILED_TO_COMPILE_INCREMENTALLY")
    }

    if (editPrivateBody) {
      file.writeText(file.readText().replace("value() = 1", "value() = 2"))
      val usesFileLink =
        getTestOmitRedundantMirrorsOverride() == false ||
          getTestCompilerToolingVersion() < KotlinToolingVersion("2.4.20-dev-6138")
      recompile(usesDefault = true, expectGraph = usesFileLink)
    }

    val original = file.readText()
    val injectable =
      if (qualifierWithDefault == null) {
        original.replace(serviceBefore, serviceAfter)
      } else {
        original.replace("other", "selected")
      }
    file.writeText(injectable)
    recompile(usesDefault = false)

    // Rebuilding only the graph must still resolve the same binding from compiled declarations.
    val graph = project.rootDir.resolve("src/main/kotlin/test/AppGraph.kt")
    graph.appendText("\nprivate fun unrelated() = Unit\n")
    recompile(usesDefault = false)

    file.writeText(original)
    recompile(usesDefault = true)
  }
}
