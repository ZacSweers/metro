// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.KotlinToolingVersion
import java.io.File
import java.net.URLClassLoader
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CompilerVersionOverrideTest {
  @Rule @JvmField val temporaryFolder = TemporaryFolder()

  @Test
  fun explicitCompilerVersionAppliesThroughoutCompilation() {
    compileWithIncorrectVersion(useAlias = false)
  }

  @Test
  fun compilerVersionAliasAppliesThroughoutCompilation() {
    compileWithIncorrectVersion(useAlias = true)
  }

  private fun compileWithIncorrectVersion(useAlias: Boolean) {
    // IDEs can ship a compiler that reports a different version in its metadata.
    val version = CompatContext.Factory.loadCompilerVersionString()
    val resources = temporaryFolder.root
    temporaryFolder.newFolder("META-INF")
    resources.resolve("META-INF/compiler.version").writeText(REPORTED_VERSION)

    val classLoader = javaClass.classLoader
    val classpath =
      if (classLoader is URLClassLoader) {
        classLoader.urLs
      } else {
        System.getProperty("java.class.path")
          .split(File.pathSeparator)
          .map {
            File(it).toURI().toURL()
          }
          .toTypedArray()
      }

    val urls = arrayOf(resources.toURI().toURL(), *classpath)
    URLClassLoader(urls, ClassLoader.getPlatformClassLoader()).use { loader ->
      val fixture =
        loader
          .loadClass(Compilation::class.java.name)
          .asSubclass(Runnable::class.java)
          .getConstructor(String::class.java, Boolean::class.javaPrimitiveType)
          .newInstance(version, useAlias)
      fixture.run()
    }
  }

  class Compilation(private val version: String, private val useAlias: Boolean) :
    MetroCompilerTest(), Runnable {
    override fun run() {
      assertThat(kotlinVersion.toString()).isEqualTo(REPORTED_VERSION)
      val options = optionsBuilder.apply {
        if (useAlias) {
          compilerVersionAliases = mapOf(REPORTED_VERSION to version)
        } else {
          compilerVersion = version
        }

        generateContributionHintsInFir =
          kotlinVersionSupportsTopLevelFirGen(KotlinToolingVersion(version))
        diagnosticLevels["SUGGEST_CLASS_INJECTION"] = MetroOptions.DiagnosticSeverity.NONE
      }

      temporaryFolder.create()
      try {
        compile(
          source(
            """
            @Inject class Box<T>(val value: T)
            @DependencyGraph interface AppGraph {
              val box: Box<String>
              @Provides fun value(): String = "OK"
            }
            fun result() = createGraph<AppGraph>().box.value
            """
              .trimIndent(),
            fileNameWithoutExtension = "Example",
          ),
          optionsBuilder = options,
        ) {
          val result = classLoader.loadClass("test.ExampleKt").getMethod("result").invoke(null)
          assertThat(result).isEqualTo("OK")
        }
      } finally {
        temporaryFolder.delete()
      }
    }
  }

  private companion object {
    const val REPORTED_VERSION = "2.2.0"
  }
}
