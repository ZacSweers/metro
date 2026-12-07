// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.ide

import com.intellij.driver.client.Remote
import com.intellij.driver.client.service
import com.intellij.driver.sdk.DeclarativeInlayRenderer
import com.intellij.driver.sdk.FileEditorManager
import com.intellij.driver.sdk.Inlay
import com.intellij.driver.sdk.WaitForException
import com.intellij.driver.sdk.getHighlights
import com.intellij.driver.sdk.openFile
import com.intellij.driver.sdk.singleProject
import com.intellij.driver.sdk.waitForIndicators
import com.intellij.ide.starter.community.IdeByLinkDownloader
import com.intellij.ide.starter.community.model.BuildType
import com.intellij.ide.starter.driver.engine.runIdeWithDriver
import com.intellij.ide.starter.ide.IdeProductProvider
import com.intellij.ide.starter.ide.installer.StandardInstaller
import com.intellij.ide.starter.junit5.hyphenateWithClass
import com.intellij.ide.starter.models.TestCase
import com.intellij.ide.starter.plugins.PluginConfigurator
import com.intellij.ide.starter.project.LocalProjectInfo
import com.intellij.ide.starter.report.ErrorReporterToCI
import com.intellij.ide.starter.runner.CurrentTestMethod
import com.intellij.ide.starter.runner.Starter
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.readLines
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.fail
import kotlin.time.Duration.Companion.minutes
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

/** Extended InlayModel that includes block element access (not in our SDK version). */
@Remote("com.intellij.openapi.editor.InlayModel")
private interface InlayModelWithBlocks {
  fun getInlineElementsInRange(startOffset: Int, endOffset: Int): List<Inlay>

  fun getBlockElementsInRange(startOffset: Int, endOffset: Int): List<Inlay>
}

/**
 * Patterns that indicate an error is Metro-related and should be reported. We filter IN Metro
 * errors rather than trying to filter OUT all unrelated IDE errors.
 */
private val METRO_ERROR_PATTERNS = listOf("metro", "dev.zacsweers.metro", "Metro")

private fun androidStudioDownloadUri(version: String, filenamePrefix: String): URI {
  val (pathType, platformSuffix) =
    when {
      System.getProperty("os.name").startsWith("Mac", ignoreCase = true) -> {
        val suffix =
          if (System.getProperty("os.arch") == "aarch64") {
            "mac_arm.dmg"
          } else {
            "mac.dmg"
          }
        "install" to suffix
      }
      System.getProperty("os.name").startsWith("Linux", ignoreCase = true) -> {
        "ide-zips" to "linux.tar.gz"
      }
      System.getProperty("os.name").startsWith("Windows", ignoreCase = true) -> {
        "install" to "windows.exe"
      }
      else -> error("Unsupported OS: ${System.getProperty("os.name")}")
    }

  return URI(
    "https://dl.google.com/android/studio/$pathType/$version/$filenamePrefix-$platformSuffix",
  )
}

private data class ExpectedDiagnostic(
  val diagnosticId: String,
  val severity: String,
  val description: String,
  /** 0-indexed line in the source where the diagnostic is expected (the line after the comment). */
  val expectedLine: Int,
)

private data class ExpectedInlay(
  val text: String,
  /** 0-indexed line in the source where the inlay is expected (the line after the comment). */
  val expectedLine: Int,
)

// Expected diagnostic comments sit above the source they cover. Keep a small window so diagnostics
// can point at nested declarations without matching unrelated highlights elsewhere in the fixture.
private const val EXPECTED_DIAGNOSTIC_LINE_WINDOW = 8

private fun platformBranch(version: String): Int {
  val components = version.split('.')
  val firstComponent = components.first().toInt()
  if (firstComponent < 2000) {
    return firstComponent
  }

  val year = firstComponent % 2000
  val release = components.getOrNull(1)?.toIntOrNull()
  requireNotNull(release) { "IDE version is missing its release number: $version" }
  return year * 10 + release
}

private fun supportsMetroIdeaPlugin(version: String): Boolean = platformBranch(version) >= 262

/** Builds a lookup from character offset to 0-indexed line number. */
private fun buildLineOffsets(sourceText: String): List<Int> {
  val lineStarts = mutableListOf(0)
  sourceText.forEachIndexed { i, c -> if (c == '\n') lineStarts.add(i + 1) }
  return lineStarts
}

private fun offsetToLine(lineStarts: List<Int>, offset: Int): Int {
  val idx = lineStarts.binarySearch(offset)
  return if (idx >= 0) idx else -(idx + 1) - 1
}

private fun String.normalizedForDiagnosticMatching(): String {
  return lineSequence().joinToString(" ") { it.trim() }.replace(Regex("\\s+"), " ")
}

/**
 * Returns source lines containing [highlightedText].
 *
 * The Driver SDK highlight type exposes the highlighted text and message, but not a source offset
 * in the version compiled here. This gives us a lightweight locality check without depending on IDE
 * internals: a diagnostic can match only if its highlighted token appears near the expectation
 * marker, unless the test can’t locate the highlighted text.
 */
private fun sourceLinesForHighlightedText(
  sourceLines: List<String>,
  highlightedText: String?,
): List<Int> {
  if (highlightedText.isNullOrBlank()) return emptyList()
  return sourceLines.mapIndexedNotNull { index, line ->
    if (line.contains(highlightedText)) index else null
  }
}

/** Parses `// METRO_DIAGNOSTIC: DIAGNOSTIC_ID,SEVERITY,description` comments from a source file. */
private fun parseExpectedDiagnostics(sourceText: String): List<ExpectedDiagnostic> {
  return sourceText.lines().mapIndexedNotNull { index, line ->
    val match = line.trim().removePrefix("// METRO_DIAGNOSTIC: ").takeIf { it != line.trim() }
    match?.split(",", limit = 3)?.let { parts ->
      require(parts.size == 3) { "METRO_DIAGNOSTIC must have 3 comma-separated fields: $line" }
      ExpectedDiagnostic(
        diagnosticId = parts[0].trim(),
        severity = parts[1].trim(),
        description = parts[2].trim(),
        expectedLine = index + 1,
      )
    }
  }
}

/** Parses `// METRO_INLAY: substring` comments from a source file. */
private fun parseExpectedInlays(sourceText: String): List<ExpectedInlay> {
  return sourceText.lines().mapIndexedNotNull { index, line ->
    val text = line.trim().removePrefix("// METRO_INLAY: ").takeIf { it != line.trim() }?.trim()
    text?.let { ExpectedInlay(text = it, expectedLine = index + 1) }
  }
}

@Suppress("NewApi") // idk why lint is running here
class MetroIdeSmokeTest {

  companion object {
    @JvmStatic
    fun ideVersions(): List<Arguments> {
      val versionOverride = System.getProperty("metro.ideVersion")
      val configuredVersions =
        if (versionOverride == null) {
          Path.of(System.getProperty("metro.ideVersions")).readLines()
        } else {
          listOf(versionOverride)
        }
      return configuredVersions
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { line ->
          // Strip inline comments
          val stripped = line.substringBefore("#").trim()
          val parts = stripped.split(":")
          // parts: [product, version, extra?]
          // IU extra = build type (rc, eap); AS extra = filename prefix
          Arguments.of(parts[0], parts[1], parts.getOrElse(2) { "" })
        }
    }
  }

  @ParameterizedTest
  @MethodSource("ideVersions")
  fun check(product: String, version: String, extra: String) {
    // IU stable uses marketing version (e.g., "2025.3.2")
    // IU prereleases use build number (e.g., "261.22158.182") + type (rc, eap)
    // AS uses build number (e.g., "2025.3.4.7") plus filename prefix when needed
    // NOTE: Run ./download-ides.sh first
    val ideProduct =
      when (product) {
        "IU" -> {
          if (extra == "rc" || extra == "eap") {
            // Prereleases: version field is the build number. Use IdeByLinkDownloader
            // to bypass PublicIdeDownloader's API query (no BuildType.RC exists, and
            // the file is already pre-downloaded by download-ides.sh).
            val buildNumber = version
            IdeProductProvider.IU.copy(
              buildNumber = buildNumber,
              buildType = extra,
              // downloadURI is required by IdeByLinkDownloader but won't be used since
              // the installer file already exists at the expected path.
              downloadURI =
                URI(
                  "https://download.jetbrains.com/idea/idea-$buildNumber${IdeProductProvider.IU.installerFileExt}",
                ),
              getInstaller = { StandardInstaller(IdeByLinkDownloader) },
            )
          } else {
            IdeProductProvider.IU.copy(version = version, buildType = BuildType.RELEASE.type)
          }
        }
        "AS" -> {
          if (extra.isNotBlank()) {
            IdeProductProvider.AI.copy(
              buildNumber = version,
              downloadURI = androidStudioDownloadUri(version, extra),
              getInstaller = { StandardInstaller(IdeByLinkDownloader) },
            )
          } else {
            IdeProductProvider.AI.copy(buildNumber = version)
          }
        }
        else -> error("Unknown product: $product")
      }

    val testProject = Path.of(System.getProperty("metro.testProject")).toAbsolutePath()

    // Parse expected diagnostics and inlays from the test source file
    val sourceText = testProject.resolve("src/main/kotlin/TestSources.kt").readText()
    val lineStarts = buildLineOffsets(sourceText)
    val sourceLines = sourceText.lines()
    val expectedDiagnostics = parseExpectedDiagnostics(sourceText)
    val expectedInlays = parseExpectedInlays(sourceText)

    // For Android Studio, suppress the ConsentDialog that blocks the IDE on startup.
    // This mirrors the approach used by Android Studio's own test infrastructure
    // (AnalyticsTestUtils.kt in JetBrains/android). The ConsentDialog checks multiple
    // conditions in order — we pre-populate data to satisfy all of them:
    //   1. AnalyticsSettings.optedIn → reads analytics.settings (hasOptedIn:true)
    //   2. ConsentOptions.getConsents() → reads consentOptions/accepted file
    //   3. hasUserBeenPromptedForOptIn → reads lastOptinPromptVersion from analytics.settings
    data class AsConsentDirs(val commonDataDir: Path, val androidPrefsDir: Path)

    val asConsentDirs =
      if (product == "AS") {
        // Pre-populate the IJ consent file so ConsentOptions thinks the user already responded.
        // Location: PathManager.getCommonDataPath()/consentOptions/accepted
        val commonDataDir = Files.createTempDirectory("idea-common-data")
        commonDataDir
          .resolve("consentOptions")
          .createDirectories()
          .resolve("accepted")
          .writeText("rsch.send.usage.stat:1.0:0:${System.currentTimeMillis()}")

        // Pre-populate analytics.settings with hasOptedIn:true AND a far-future
        // lastOptinPromptVersion so the re-prompt check also passes.
        val androidPrefsDir = Files.createTempDirectory("android-prefs")
        androidPrefsDir
          .resolve("analytics.settings")
          .writeText(
            """{"userId":"00000000-0000-0000-0000-000000000000","hasOptedIn":true,"debugDisablePublishing":true,"saltSkew":-1,"lastOptinPromptVersion":"9999.9999"}""",
          )

        AsConsentDirs(commonDataDir, androidPrefsDir)
      } else {
        null
      }

    val testCase = TestCase(ideProduct, LocalProjectInfo(testProject))

    val testContext =
      Starter.newContext(CurrentTestMethod.hyphenateWithClass(), testCase)
        .apply {
          if (supportsMetroIdeaPlugin(version)) {
            val archivePath = System.getProperty("metro.ideaPluginArchive")
            require(!archivePath.isNullOrBlank()) {
              "Set METRO_IDEA_PLUGIN_ARCHIVE or -PmetroIdeaPluginArchive to the buildPlugin ZIP"
            }
            val archive = Path.of(archivePath)
            require(Files.isRegularFile(archive)) {
              "Metro IDEA plugin archive does not exist: $archive"
            }
            PluginConfigurator(this).installPluginFromPath(archive)
          }
        }
        .prepareProjectCleanImport()
        .addProjectToTrustedLocations()
        .applyVMOptionsPatch {
          // Silence the JBR's CDS warning about java.system.class.loader being set
          // (the IDE uses PathClassLoader, which trips the warning every launch).
          addLine("-Xlog:cds=off")

          // Enable third-party compiler plugins (like Metro) in the Kotlin IDE plugin's FIR
          // analysis.
          // RegistryValue falls back to system properties, so this works for Registry.get() calls.
          addSystemProperty("kotlin.k2.only.bundled.compiler.plugins.enabled", false)

          // Disable VCS integration to avoid git popups for IDE-generated files
          addSystemProperty("vcs.log.index.git", false)
          addSystemProperty("git.showDialogsOnUnversionedFiles", false)

          // Suppress first-run dialogs that block on CI
          addSystemProperty("jb.consents.confirmation.enabled", false)
          addSystemProperty("idea.initially.ask.config", "never")
          addSystemProperty("disable.android.first.run", true)
          addSystemProperty("jb.privacy.policy.text", "<!--999.999-->")
          addSystemProperty("ide.show.tips.on.startup.default.value", false)

          if (asConsentDirs != null) {
            addSystemProperty("disable.android.analytics.consent.dialog", true)
            addSystemProperty("google.login.enable.startup.sign.in.dialog", false)
            addSystemProperty(
              "idea.common.data.path",
              asConsentDirs.commonDataDir.toAbsolutePath().toString(),
            )
            addSystemProperty(
              "ANDROID_PREFS_ROOT",
              asConsentDirs.androidPrefsDir.toAbsolutePath().toString(),
            )
          }
        }

    // Collect highlights and inlays inside the driver block, assert after IDE closes.
    // This lets us check the IDE logs first for a more useful error message.
    data class HighlightData(
      val severity: String,
      val description: String?,
      val highlightedText: String?,
      val highlightedTextLines: List<Int>,
    )
    data class InlayData(val offset: Int, val text: String?, val isBlock: Boolean)

    val collectedHighlights = mutableListOf<HighlightData>()
    val collectedInlays = mutableListOf<InlayData>()
    var analysisException: WaitForException? = null

    val result =
      testContext.runIdeWithDriver().useDriverAndCloseIde {
        // Wait for Gradle import + indexing to complete.
        // waitSmartLongEnough (default=true) requires 10 consecutive seconds with no indicators
        // before returning, which is enough to catch the brief gap before Gradle import starts.
        waitForIndicators(3.minutes)

        // Open the test source file and wait for code analysis to complete.
        // This triggers FIR analysis with Metro extensions.
        try {
          openFile("src/main/kotlin/TestSources.kt", singleProject())
        } catch (e: WaitForException) {
          analysisException = e
          return@useDriverAndCloseIde
        }

        waitForIndicators(3.minutes)

        val project = singleProject()
        val editor = service<FileEditorManager>(project).getSelectedTextEditor()
        checkNotNull(editor) { "No editor open after opening TestSources.kt" }

        val document = editor.getDocument()

        // Collect highlights
        val highlights = getHighlights(document, project)
        collectedHighlights += highlights.map {
          HighlightData(
            severity = it.getSeverity().getName(),
            description = it.getDescription(),
            highlightedText = it.getText(),
            highlightedTextLines = sourceLinesForHighlightedText(sourceLines, it.getText()),
          )
        }

        // Collect inlays (both inline and block)
        val inlayModel = cast(editor.getInlayModel(), InlayModelWithBlocks::class)
        val docLength = document.getText().length
        fun collectInlays(inlays: List<Inlay>, isBlock: Boolean) = inlays.map { inlay ->
          val text =
            if (isBlock) {
              // We can't really get much out of these
              inlay.getRenderer().toString()
            } else {
              cast(inlay.getRenderer(), DeclarativeInlayRenderer::class)
                .getPresentationList()
                .getEntries()
                .joinToString("") { it.getText() }
            }
          InlayData(offset = inlay.getOffset(), text = text, isBlock = isBlock)
        }
        val inlineInlays =
          collectInlays(inlayModel.getInlineElementsInRange(0, docLength), isBlock = false)
        val blockInlays =
          collectInlays(inlayModel.getBlockElementsInRange(0, docLength), isBlock = true)
        collectedInlays += inlineInlays + blockInlays
      }

    // Check for IDE runtime failure (e.g. process crash)
    result.failureError?.let { fail("IDE run failed", it) }

    val logsDir = result.runContext.logsDir

    // If openFile timed out, analysis likely crashed. Check logs for Metro FIR errors.
    if (analysisException != null) {
      val metroErrors = collectMetroErrors(logsDir)
      fail(
        buildString {
          appendLine("Analysis timed out (WaitForException), suggesting a FIR crash.")
          if (metroErrors.isNotEmpty()) {
            appendLine("Metro-related errors found:")
            metroErrors.forEach { e ->
              appendLine("  ${e.messageText}")
              appendLine("  ${e.stackTraceContent}")
            }
          } else {
            // No structured errors found — fall back to scanning idea.log directly
            val logCrashes = findMetroLogCrashes(logsDir)
            if (logCrashes != null) {
              appendLine("Metro-related crashes found in idea.log:")
              appendLine(logCrashes)
            } else {
              appendLine("No Metro-related errors found in logs.")
            }
          }
        },
        analysisException,
      )
    }

    // Verify Metro extensions were actually loaded by checking idea.log.
    // Check this before highlights — if extensions weren't enabled, highlights will be empty.
    val ideaLogLines = logsDir.resolve("idea.log").readLines()
    if (supportsMetroIdeaPlugin(version)) {
      val loadedPluginLines = ideaLogLines.filter { it.contains("Loaded custom plugins:") }
      val metroPluginLoaded = loadedPluginLines.any { it.contains("Metro (") }
      if (!metroPluginLoaded) {
        fail(
          buildString {
            appendLine("The packaged Metro IDEA plugin was not loaded.")
            appendLine("Loaded custom plugins lines:")
            if (loadedPluginLines.isEmpty()) {
              appendLine("  <missing>")
            } else {
              loadedPluginLines.forEach { appendLine(it) }
            }
          },
        )
      }
    }

    val skipPattern = "Skipping enabling Metro extensions"
    val skipIndex = ideaLogLines.indexOfFirst { it.contains(skipPattern) }
    if (skipIndex != -1) {
      val context = ideaLogLines.subList(skipIndex, minOf(skipIndex + 6, ideaLogLines.size))
      fail("Metro extensions were not enabled!\n" + context.joinToString("\n"))
    }

    val errors = mutableListOf<String>()

    // A diagnostic ID alone is not enough here. Some IDE versions include Metro's diagnostic ID in
    // highlight descriptions, which proves the diagnostic kind but not the message or source range.
    // We still require the expected message snippet and a nearby highlighted token so fixture drift
    // fails loudly when a checker moves or rewrites a diagnostic.
    fun highlightMatchesDiagnostic(h: HighlightData, expected: ExpectedDiagnostic): Boolean {
      if (h.severity != expected.severity) return false
      val desc = h.description ?: return false
      val lineIsClose =
        h.highlightedTextLines.isEmpty() ||
          h.highlightedTextLines.any { line ->
            line >= expected.expectedLine &&
              line <= expected.expectedLine + EXPECTED_DIAGNOSTIC_LINE_WINDOW
          }
      if (!lineIsClose) return false

      val actualDescription = desc.normalizedForDiagnosticMatching()
      val expectedDescription = expected.description.normalizedForDiagnosticMatching()
      val messageMatches = actualDescription.contains(expectedDescription)
      if (!messageMatches) return false

      val hasDiagnosticId =
        desc.contains("[${expected.diagnosticId}]") || desc.contains(expected.diagnosticId)
      val highlightedText = h.highlightedText ?: return hasDiagnosticId
      return hasDiagnosticId || expectedDescription.contains(highlightedText)
    }

    // Verify expected diagnostics are present
    for (expected in expectedDiagnostics) {
      val found = collectedHighlights.any { highlightMatchesDiagnostic(it, expected) }
      if (!found) {
        errors +=
          "Missing expected ${expected.severity} [${expected.diagnosticId}]: ${expected.description}"
      }
    }

    // Check for unexpected ERROR diagnostics (e.g., UNRESOLVED_REFERENCE)
    val unexpectedErrors = collectedHighlights.filter { h ->
      h.severity == "ERROR" &&
        expectedDiagnostics.none { expected -> highlightMatchesDiagnostic(h, expected) }
    }
    for (unexpected in unexpectedErrors) {
      errors += "Unexpected ERROR: ${unexpected.description}"
    }

    // Verify expected inlays are present
    for (expected in expectedInlays) {
      val found = collectedInlays.any { inlay -> inlay.text?.contains(expected.text) == true }
      if (!found) {
        errors += "Missing expected inlay containing '${expected.text}'"
      }
    }

    // TODO Assert on companion object inlay once we have a test case for it

    if (errors.isNotEmpty()) {
      val allHighlightsSummary =
        collectedHighlights
          .filter { it.description != null }
          .joinToString("\n") {
            val lines =
              it.highlightedTextLines.joinToString { line -> (line + 1).toString() }.ifEmpty { "?" }
            "  [${it.severity} lines $lines] ${it.description} (text='${it.highlightedText}')"
          }
      val allInlaySummary =
        collectedInlays.joinToString("\n") {
          val line = offsetToLine(lineStarts, it.offset) + 1
          "  [${if (it.isBlock) "block" else "inline"} line $line] ${it.text ?: "(no text)"}"
        }
      fail(
        "Smoke test failures:\n" +
          errors.joinToString("\n") { "  - $it" } +
          "\n\nAll highlights with descriptions:\n$allHighlightsSummary" +
          "\n\nAll inlays:\n$allInlaySummary",
      )
    }

    // Scan IDE logs for internal errors collected by the performance testing plugin.
    // These are exceptions caught by the IDE's MessageBus and written to an errors/ directory.
    // We only report Metro-related errors — other IDE errors are ignored.
    val metroErrors = collectMetroErrors(logsDir)

    if (metroErrors.isNotEmpty()) {
      fail(
        "Metro caused ${metroErrors.size} internal error(s) during analysis:\n" +
          metroErrors.joinToString("\n---\n") { e -> "${e.messageText}\n${e.stackTraceContent}" },
      )
    }
  }
}

/** Check if an error is Metro-related based on message or stack trace. */
private fun isMetroRelatedError(messageText: String, stackTrace: String): Boolean {
  return METRO_ERROR_PATTERNS.any { pattern ->
    messageText.contains(pattern, ignoreCase = true) ||
      stackTrace.contains(pattern, ignoreCase = true)
  }
}

/** Collect Metro-related errors from the IDE's error reporter output. */
private fun collectMetroErrors(logsDir: Path) =
  ErrorReporterToCI.collectErrors(logsDir).filter { error ->
    isMetroRelatedError(error.messageText, error.stackTraceContent)
  }

/**
 * Scan idea.log for Metro-related crash stack traces. Returns context lines around each occurrence
 * of `dev.zacsweers.metro` in the log, capturing the exception cause.
 */
private fun findMetroLogCrashes(logsDir: Path): String? {
  val lines =
    try {
      logsDir.resolve("idea.log").readLines()
    } catch (_: Exception) {
      return null
    }

  val metroIndices = lines.indices.filter { i -> lines[i].contains("dev.zacsweers.metro") }

  if (metroIndices.isEmpty()) return null

  // Collect context windows around each Metro mention, merging overlaps
  val contextLines = buildSet {
    for (idx in metroIndices) {
      for (i in maxOf(0, idx - 5)..minOf(lines.lastIndex, idx + 2)) {
        add(i)
      }
    }
  }
    .sorted()

  return contextLines.joinToString("\n") { lines[it] }
}
