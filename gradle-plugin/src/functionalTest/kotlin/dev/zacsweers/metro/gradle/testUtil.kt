// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.gradle

import com.autonomousapps.kit.GradleBuilder.build
import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.Source
import com.autonomousapps.kit.Source.Companion.DEFAULT_SOURCE_SET
import com.autonomousapps.kit.Source.Companion.kotlin
import com.autonomousapps.kit.SourceType
import com.autonomousapps.kit.truth.BuildResultSubject
import com.autonomousapps.kit.truth.TestKitTruth.Companion.assertThat
import dev.zacsweers.metro.compiler.internal.isTopLevelFirGenerationSupported
import java.io.File
import java.net.URLClassLoader
import java.nio.file.Files.readAttributes
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import java.util.Locale
import kotlin.io.path.absolute
import kotlin.io.path.exists
import kotlin.io.path.getLastModifiedTime
import kotlin.test.assertContains
import kotlin.test.fail
import org.gradle.testkit.runner.BuildResult
import org.intellij.lang.annotations.Language
import org.jetbrains.kotlin.compiler.plugin.devkit.test.TEST_COMPILER_VERSION

// TODO dedupe with MetroCompilerTest
private val CLASS_NAME_REGEX = Regex("(class|object|interface) (?<name>[a-zA-Z0-9_]+)")
private val FUNCTION_NAME_REGEX = Regex("fun( <[a-zA-Z0-9_]+>)? (?<name>[a-zA-Z0-9_]+)")
private val DEFAULT_IMPORTS = listOf("dev.zacsweers.metro.*")
private val FILE_PATH_REGEX = Regex("file://.*?/(?=[^/]+\\.kt)")

const val DEBUGGING_ARGS =
  """-Dkotlin.daemon.jvm.options="-agentlib:jdwp=transport=dt_socket\,server=n\,suspend=y\,address=5005""""

fun getTestOmitRedundantMirrorsOverride(): Boolean? =
  System.getProperty("metro.testOmitRedundantMirrors")?.toBooleanStrict()

fun getTestCircuitVersion(): String = System.getProperty("metro.circuitVersion")

fun getDevkitVersion(): String = System.getProperty("metro.devkitVersion")

fun String.cleanOutputLine(): String =
  FILE_PATH_REGEX.replace(trimEnd(), "").lineSequence().joinToString("\n") { it.trimEnd() }

/**
 * Loads the main classes of a [GradleProject].
 *
 * @param target KMP target name (defaults to `"jvm"`). Classes are read from
 *   `build/classes/kotlin/<target>/main` to match the multiplatform output layout. Pass `null` for
 *   the plain JVM layout `build/classes/kotlin/main`.
 */
fun GradleProject.classLoader(target: String? = "jvm"): ClassLoader {
  val pathSuffix = if (target != null) "$target/main" else "main"
  val rootClassesDir = rootDir.toPath().resolve("build/classes/kotlin/$pathSuffix").absolute()

  check(rootClassesDir.exists()) {
    "Root classes dir not found: ${rootClassesDir.toAbsolutePath()}"
  }

  val subprojectClassesDirs = subprojects.map { subproject ->
    val dir =
      rootDir
        .toPath()
        .resolve("${subproject.name.replace(':', '/')}/build/classes/kotlin/$pathSuffix")
        .absolute()
    check(rootClassesDir.exists()) {
      "Subproject ${subproject.name} classes dir not found: ${dir.toAbsolutePath()}"
    }
    dir.toUri().toURL()
  }

  return URLClassLoader(
    // Include the original classpaths and the output directory to be able to load classes from
    // dependencies.
    (subprojectClassesDirs + rootClassesDir.toUri().toURL()).toTypedArray(),
    this::class.java.classLoader,
  )
}

/** Returns a [Source] representation of this [source]. This includes common imports from Metro. */
fun source(
  @Language("kotlin") source: String,
  fileNameWithoutExtension: String? = null,
  packageName: String = "test",
  sourceSet: String = DEFAULT_SOURCE_SET,
  includeDefaultImports: Boolean = true,
  vararg extraImports: String,
): Source {
  @Suppress("DEPRECATION")
  val fileName =
    fileNameWithoutExtension
      ?: CLASS_NAME_REGEX.find(source)?.groups?.get("name")?.value
      ?: FUNCTION_NAME_REGEX.find(source)?.groups?.get("name")?.value?.capitalize(Locale.US)
      ?: "source"
  return kotlin(
      buildString {
        // Package statement
        appendLine("package $packageName")

        // Imports
        val imports = buildList {
          if (includeDefaultImports) {
            addAll(DEFAULT_IMPORTS)
          }
          addAll(extraImports)
        }
        for (import in imports) {
          appendLine("import $import")
        }

        appendLine()
        appendLine()
        appendLine(source.trimIndent())
      },
    )
    .withSourceSet(sourceSet)
    .withPath(packageName, fileName)
    .build()
}

fun Source.copy(
  @Language("Kotlin") newContent: String,
  includeDefaultImports: Boolean = true,
): Source {
  return when (sourceType) {
    SourceType.KOTLIN -> {
      source(
        newContent,
        fileNameWithoutExtension = name,
        includeDefaultImports = includeDefaultImports,
      )
    }
    else -> error("Unsupported source: $sourceType")
  }
}

fun buildAndAssertThat(projectDir: File, args: String, body: BuildResultSubject.() -> Unit) {
  val result = build(projectDir, *args.split(' ').toTypedArray())
  assertThat(result).body()
}

fun BuildResult.assertOutputContains(text: String) {
  val output = output.cleanOutputLine()
  assertContains(output, text)
}

fun String.toKotlinVersion(): KotlinVersion =
  substringBefore("-").split(".").let { (major, minor, patch) ->
    KotlinVersion(major.toInt(), minor.toInt(), patch.toInt())
  }

// Overload that accepts a map of exp
fun BuildResult.assertOutputContainsOnDifferentKotlinVersions(map: Map<String, String>) {
  val mapped = map.mapKeys { it.key.toKotlinVersion() }
  val testCompilerVersion = getTestCompilerVersion().toKotlinVersion()
  val outputForVersion =
    mapped[testCompilerVersion]
      ?: mapped.entries.filter { it.key <= testCompilerVersion }.maxByOrNull { it.key }?.value
      ?: error("No output found for version $testCompilerVersion or any lower version")
  assertOutputContains(outputForVersion)
}

fun getTestCompilerVersion(): String = TEST_COMPILER_VERSION.toString()

fun getTestCompilerRepositoryUrl(): String? =
  System.getProperty("dev.zacsweers.metro.gradle.test.kotlin-repo-url")

fun getTestCompilerToolingVersion(): KotlinToolingVersion = TEST_COMPILER_VERSION

fun KotlinToolingVersion.supportsTopLevelFirGen(): Boolean {
  return isTopLevelFirGenerationSupported(isDev) { minimumVersion ->
    this >= KotlinToolingVersion(minimumVersion)
  }
}

/**
 * Invokes the `main` function from the compiled test sources and returns the result.
 *
 * @param className the fully qualified class name containing the main function (defaults to
 *   "test.MainKt")
 * @param target optional KMP target name forwarded to [classLoader]
 * @return the result of invoking the main function, cast to type [T]
 */
inline fun <reified T> GradleProject.invokeMain(
  className: String = "test.MainKt",
  target: String? = "jvm",
): T {
  return classLoader(target)
    .loadClass(className)
    .declaredMethods
    .first { it.name == "main" }
    .invoke(null) as T
}

internal fun File.resolveSafe(relative: String): File {
  val dir = this
  return resolve(relative).apply {
    if (!exists()) {
      fail(
        "Could not find $relative in $dir. Files are:\n${dir.walkTopDown().filter { it.isFile }.joinToString("\n")}",
      )
    }
  }
}

val Path.snapshot: FileSnapshot
  get() {
    return FileSnapshot(
      fileKey = readAttributes(this, BasicFileAttributes::class.java).fileKey(),
      lastModified = getLastModifiedTime(),
    )
  }

data class FileSnapshot(val fileKey: Any?, val lastModified: FileTime)
