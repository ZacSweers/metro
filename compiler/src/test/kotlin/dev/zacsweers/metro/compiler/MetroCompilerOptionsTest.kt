// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.KotlinToolingVersion
import dev.zacsweers.metro.compiler.ir.graph.directBindingSize
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.jetbrains.kotlin.compiler.plugin.CliOptionProcessingException
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.name.ClassId
import org.junit.Test

class MetroCompilerOptionsTest {

  private val compatContext by lazy { CompatContext.create() }

  @Test
  fun `the compiler reports an explicit opt-in to JVM scoped value caching`() {
    val processor = MetroCommandLineProcessor()
    val option = processor.pluginOptions.single { it.optionName == "cache-jvm-scoped-values" }
    val defaults = loadOptions("2.4.20")
    assertThat(defaults.cacheJvmScopedValues).isFalse()

    val configured = loadOptions("2.4.20") { processor.processOption(option, "true", this) }
    val report = Json.encodeToJsonElement(MetroOptions.serializer(), configured).jsonObject
    assertThat(report["cacheJvmScopedValues"]).isEqualTo(JsonPrimitive(true))
  }

  @Test
  fun `function chunking override stays unset until explicitly configured`() {
    assertThat(MetroOptions.buildOptions {}.toBuilder().functionChunkingFactor).isNull()
    assertThat(loadOptions("2.4.20").toBuilder().functionChunkingFactor).isNull()
  }

  @Test
  fun `function chunking factor follows tracing when the override is absent`() {
    val options = loadOptions("2.4.20")
    assertThat(options.functionChunkingFactor).isEqualTo(1f)

    val traced = options.toBuilder().apply { enableRuntimeTracing = true }.build()
    assertThat(traced.functionChunkingFactor).isEqualTo(0.8f)

    val untraced = traced.toBuilder().apply { enableRuntimeTracing = false }.build()
    assertThat(untraced.functionChunkingFactor).isEqualTo(1f)
  }

  @Test
  fun `an explicit factor matching the default survives a tracing change`() {
    val options = MetroOptions.buildOptions { functionChunkingFactor = 1f }
    val traced = options.toBuilder().apply { enableRuntimeTracing = true }.build()
    assertThat(traced.functionChunkingFactor).isEqualTo(1f)
  }

  @Test
  fun `raw and CLI options preserve positive finite function chunking factors`() {
    for (factor in listOf(Float.MIN_VALUE, 0.5f, 1f, 1.5f, Float.MAX_VALUE)) {
      val options = MetroOptions.buildOptions {
        applyRawOption("function-chunking-factor", factor.toString())
      }
      assertThat(options.functionChunkingFactor).isEqualTo(factor)

      val loaded =
        loadOptions("2.4.20") {
          MetroOption.FUNCTION_CHUNKING_FACTOR.raw.put(this, factor.toString())
        }
      assertThat(loaded.functionChunkingFactor).isEqualTo(factor)
    }
  }

  @Test
  fun `serialization and tracing changes preserve function chunking overrides`() {
    for (factor in listOf(null, 0.5f, 1f, 1.5f)) {
      val options = MetroOptions.buildOptions { functionChunkingFactor = factor }
      val encoded = Json.encodeToString(MetroOptions.serializer(), options)
      val restored = Json.decodeFromString(MetroOptions.serializer(), encoded)
      val builder = restored.toBuilder()

      for (tracing in listOf(true, false)) {
        builder.enableRuntimeTracing = tracing
        assertThat(builder.build().toBuilder().functionChunkingFactor).isEqualTo(factor)
      }
    }
  }

  @Test
  fun `serialization preserves the original limits and applies the factor once`() {
    val options = MetroOptions.buildOptions {
      functionChunkingFactor = 0.5f
      statementsPerInitFun = 9
      multibindingChunkSize = 11
      multibindingGetterThreshold = 15
    }

    val encoded = Json.encodeToJsonElement(MetroOptions.serializer(), options).jsonObject
    assertThat(encoded["functionChunkingFactor"]).isEqualTo(JsonPrimitive(0.5f))
    assertThat(encoded["statementsPerInitFun"]).isEqualTo(JsonPrimitive(9))
    assertThat(encoded["multibindingChunkSize"]).isEqualTo(JsonPrimitive(11))
    assertThat(encoded["multibindingGetterThreshold"]).isEqualTo(JsonPrimitive(15))

    val restored = Json.decodeFromJsonElement(MetroOptions.serializer(), encoded)
    assertThat(restored.statementsPerInitFun).isEqualTo(4)
    assertThat(restored.multibindingChunkSize).isEqualTo(5)
    assertThat(restored.multibindingGetterThreshold).isEqualTo(7)
    assertThat(restored.maxInlineBindingDepth).isEqualTo(32)
  }

  @Test
  fun `tracing leaves room for instrumentation by default`() {
    val untraced = MetroOptions()
    val traced = MetroOptions(enableRuntimeTracing = true)

    assertThat(untraced.statementsPerInitFun).isEqualTo(25)
    assertThat(untraced.multibindingChunkSize).isEqualTo(64)
    assertThat(untraced.multibindingGetterThreshold).isEqualTo(25)
    assertThat(untraced.maxInlineBindingDepth).isEqualTo(64)

    assertThat(traced.statementsPerInitFun).isEqualTo(20)
    assertThat(traced.multibindingChunkSize).isEqualTo(51)
    assertThat(traced.multibindingGetterThreshold).isEqualTo(20)
    assertThat(traced.maxInlineBindingDepth).isEqualTo(51)
  }

  @Test
  fun `an explicit factor scales configured limits once and rounds down`() {
    val options = MetroOptions.buildOptions {
      functionChunkingFactor = 1.5f
      statementsPerInitFun = 3
      multibindingChunkSize = 5
      multibindingGetterThreshold = 7
    }

    for (tracing in listOf(false, true)) {
      val rebuilt = options.toBuilder().apply { enableRuntimeTracing = tracing }.build()
      assertThat(rebuilt.statementsPerInitFun).isEqualTo(4)
      assertThat(rebuilt.multibindingChunkSize).isEqualTo(7)
      assertThat(rebuilt.multibindingGetterThreshold).isEqualTo(10)
      assertThat(rebuilt.maxInlineBindingDepth).isEqualTo(96)
    }
  }

  @Test
  fun `disabling tracing restores the original chunking limits`() {
    val traced = MetroOptions.buildOptions {
      enableRuntimeTracing = true
      statementsPerInitFun = 11
      multibindingChunkSize = 13
      multibindingGetterThreshold = 17
    }

    val untraced = traced.toBuilder().apply { enableRuntimeTracing = false }.build()
    assertThat(untraced.statementsPerInitFun).isEqualTo(11)
    assertThat(untraced.multibindingChunkSize).isEqualTo(13)
    assertThat(untraced.multibindingGetterThreshold).isEqualTo(17)
    assertThat(untraced.maxInlineBindingDepth).isEqualTo(64)
  }

  @Test
  fun `changing and clearing the factor uses the original chunking limits`() {
    val options = MetroOptions.buildOptions {
      enableRuntimeTracing = true
      functionChunkingFactor = 0.5f
    }

    val changed = options.toBuilder().apply { functionChunkingFactor = 2f }.build()
    assertThat(changed.statementsPerInitFun).isEqualTo(50)
    assertThat(changed.multibindingChunkSize).isEqualTo(128)
    assertThat(changed.multibindingGetterThreshold).isEqualTo(50)
    assertThat(changed.maxInlineBindingDepth).isEqualTo(128)

    val cleared = changed.toBuilder().apply { functionChunkingFactor = null }.build()
    assertThat(cleared.statementsPerInitFun).isEqualTo(20)
    assertThat(cleared.multibindingChunkSize).isEqualTo(51)
    assertThat(cleared.multibindingGetterThreshold).isEqualTo(20)
    assertThat(cleared.maxInlineBindingDepth).isEqualTo(51)
  }

  @Test
  fun `small factors keep enabled limits usable`() {
    val options = MetroOptions.buildOptions { functionChunkingFactor = 0.01f }

    assertThat(options.statementsPerInitFun).isEqualTo(1)
    assertThat(options.multibindingChunkSize).isEqualTo(2)
    assertThat(options.multibindingGetterThreshold).isEqualTo(1)
    assertThat(options.maxInlineBindingDepth).isEqualTo(1)
  }

  @Test
  fun `increasing the factor leaves disabled chunking and a zero getter threshold intact`() {
    for (size in listOf(-1, 0, 1)) {
      val options = MetroOptions.buildOptions {
        functionChunkingFactor = 2f
        multibindingChunkSize = size
        multibindingGetterThreshold = 0
      }

      assertThat(options.multibindingChunkSize).isEqualTo(size)
      assertThat(options.multibindingGetterThreshold).isEqualTo(0)
    }
  }

  @Test
  fun `function chunking factor rejects invalid values`() {
    for (input in listOf("", "abc", "0", "-0.5", "NaN", "Infinity", "-Infinity", "1e40", "1e-50")) {
      assertThrows<IllegalArgumentException> {
          MetroOptions.buildOptions { applyRawOption("function-chunking-factor", input) }
        }
        .hasMessageThat()
        .contains("function-chunking-factor must be a positive finite float")
    }
  }

  @Test
  fun `the CLI reports an invalid factor as an option error`() {
    val processor = MetroCommandLineProcessor()
    val option = MetroOption.FUNCTION_CHUNKING_FACTOR.raw.cliOption
    assertThrows<CliOptionProcessingException> {
        processor.processOption(option, "NaN", createCompilerConfiguration())
      }
      .hasMessageThat()
      .contains("function-chunking-factor must be a positive finite float")
  }

  @Test
  fun `default binding sizes follow the target, factor and tracing`() {
    val builder = loadOptions("2.4.20").toBuilder()

    fun checkSize(expression: Int, other: Int) {
      val options = builder.build()
      assertThat(options.directBindingSize(isJvm = true)).isEqualTo(expression)
      assertThat(options.directBindingSize(isJvm = false)).isEqualTo(other)
    }

    checkSize(expression = 112, other = 768)
    builder.enableRuntimeTracing = true
    checkSize(expression = 89, other = 614)
    builder.functionChunkingFactor = 1.5f
    checkSize(expression = 168, other = 1152)
    builder.functionChunkingFactor = Float.MIN_VALUE
    checkSize(expression = 1, other = 1)
  }

  @Test
  fun `an explicit inline binding size leaves other limits scaled`() {
    for (size in listOf(1, 768, Int.MAX_VALUE)) {
      val options =
        loadOptions("2.4.20") {
          MetroOption.MAX_INLINE_BINDING_SIZE.raw.put(this, size.toString())
          MetroOption.FUNCTION_CHUNKING_FACTOR.raw.put(this, "0.5")
        }

      assertThat(options.directBindingSize(isJvm = true)).isEqualTo(size)
      assertThat(options.directBindingSize(isJvm = false)).isEqualTo(size)
      assertThat(options.maxInlineBindingDepth).isEqualTo(32)
      assertThat(options.statementsPerInitFun).isEqualTo(12)
      assertThat(options.multibindingChunkSize).isEqualTo(32)
      assertThat(options.multibindingGetterThreshold).isEqualTo(12)
    }
  }

  @Test
  fun `IDE serialization preserves explicit sizes including both platform defaults`() {
    val processor = MetroCommandLineProcessor()
    val option = MetroOption.MAX_INLINE_BINDING_SIZE.raw.cliOption
    val report = Json { encodeDefaults = true }
    val serializer = MetroOptions.serializer()
    val defaults = loadOptions("2.4.20", isIde = true)
    assertThat(defaults.maxInlineBindingSize).isNull()

    for (size in listOf(16, 112, 768, 1024)) {
      val options =
        loadOptions("2.4.20", isIde = true) {
          processor.processOption(option, size.toString(), this)
        }
      val encoded = report.encodeToJsonElement(serializer, options).jsonObject
      assertThat(encoded["maxInlineBindingSize"]).isEqualTo(JsonPrimitive(size))

      val builder = report.decodeFromJsonElement(serializer, encoded).toBuilder()
      builder.enableRuntimeTracing = true
      assertThat(builder.build().directBindingSize(isJvm = true)).isEqualTo(size)
      builder.maxInlineBindingSize = null
      assertThat(builder.build().directBindingSize(isJvm = true)).isEqualTo(89)
      assertThat(builder.build().directBindingSize(isJvm = false)).isEqualTo(614)
    }
  }

  @Test
  fun `inline binding size requires a positive integer`() {
    val processor = MetroCommandLineProcessor()
    val option = MetroOption.MAX_INLINE_BINDING_SIZE.raw.cliOption
    val message = "max-inline-binding-size must be a positive integer"
    for (input in listOf("", "abc", "0", "-1", "1.5", "2147483648")) {
      assertThrows<IllegalArgumentException> {
          MetroOptions.buildOptions { applyRawOption("max-inline-binding-size", input) }
        }
        .hasMessageThat()
        .contains(message)
      assertThrows<CliOptionProcessingException> {
          processor.processOption(option, input, createCompilerConfiguration())
        }
        .hasMessageThat()
        .contains(message)
    }

    assertThrows<IllegalArgumentException> {
        MetroOptions.buildOptions { maxInlineBindingSize = 0 }
      }
      .hasMessageThat()
      .contains(message)
  }

  @Test
  fun `multibinding chunks default to 64 entries`() {
    assertThat(MetroOptions.buildOptions {}.multibindingChunkSize).isEqualTo(64)
    assertThat(loadOptions("2.4.20").multibindingChunkSize).isEqualTo(64)
  }

  @Test
  fun `raw compiler options preserve the multibinding chunk size`() {
    for (size in listOf(-1, 0, 1, 2, 128)) {
      val options = MetroOptions.buildOptions {
        applyRawOption("multibinding-chunk-size", size.toString())
      }
      assertThat(options.multibindingChunkSize).isEqualTo(size)
      assertThat(options.toBuilder().build().multibindingChunkSize).isEqualTo(size)

      val loaded =
        loadOptions("2.4.20") {
          MetroOption.MULTIBINDING_CHUNK_SIZE.raw.put(this, size.toString())
        }
      assertThat(loaded.multibindingChunkSize).isEqualTo(size)
    }
  }

  @Test
  fun `provider getters are disabled by default`() {
    assertThat(MetroOptions.buildOptions {}.forceProviderGetters).isFalse()
    assertThat(loadOptions("2.4.20").forceProviderGetters).isFalse()
  }

  @Test
  fun `provider getters can be configured through raw compiler options`() {
    for (enabled in listOf(false, true)) {
      val options = MetroOptions.buildOptions {
        applyRawOption("force-provider-getters", enabled.toString())
      }
      assertThat(options.forceProviderGetters).isEqualTo(enabled)
      assertThat(options.toBuilder().build().forceProviderGetters).isEqualTo(enabled)

      val loaded =
        loadOptions("2.4.20") {
          MetroOption.FORCE_PROVIDER_GETTERS.raw.put(this, enabled.toString())
        }
      assertThat(loaded.forceProviderGetters).isEqualTo(enabled)
    }
  }

  @Test
  fun `switching providers leave the indexed binding cache off by default`() {
    val options =
      loadOptions("2.4.20") {
        MetroOption.ENABLE_SWITCHING_PROVIDERS.raw.put(this, "true")
      }
    assertThat(options.indexedBindingCache).isEqualTo(IndexedBindingCacheMode.NONE)
  }

  @Test
  fun `raw and CLI options configure the indexed binding cache`() {
    for (mode in IndexedBindingCacheMode.entries) {
      val options = MetroOptions.buildOptions {
        applyRawOption("indexed-binding-cache", mode.name.lowercase())
      }
      assertThat(options.indexedBindingCache).isEqualTo(mode)
      assertThat(options.toBuilder().build().indexedBindingCache).isEqualTo(mode)

      val loaded =
        loadOptions("2.4.20") {
          MetroOption.INDEXED_BINDING_CACHE.raw.put(this, " ${mode.name} ")
        }
      assertThat(loaded.indexedBindingCache).isEqualTo(mode)
    }
  }

  @Test
  fun `the CLI rejects unknown indexed cache modes`() {
    val processor = MetroCommandLineProcessor()
    val option = MetroOption.INDEXED_BINDING_CACHE.raw.cliOption
    assertThrows<CliOptionProcessingException> {
        processor.processOption(option, "mixed", createCompilerConfiguration())
      }
      .hasMessageThat()
      .contains("none, value_only, all")
  }

  @Test
  fun `the indexed binding cache threshold defaults to eight`() {
    assertThat(MetroOptions.buildOptions {}.indexedBindingCacheThreshold).isEqualTo(8)
    assertThat(loadOptions("2.4.20").indexedBindingCacheThreshold).isEqualTo(8)
  }

  @Test
  fun `raw and CLI options configure the indexed binding cache threshold`() {
    for (threshold in listOf(1, 16)) {
      val options = MetroOptions.buildOptions {
        applyRawOption("indexed-binding-cache-threshold", threshold.toString())
      }
      assertThat(options.indexedBindingCacheThreshold).isEqualTo(threshold)
      assertThat(options.toBuilder().build().indexedBindingCacheThreshold).isEqualTo(threshold)

      val loaded =
        loadOptions("2.4.20") {
          MetroOption.INDEXED_BINDING_CACHE_THRESHOLD.raw.put(this, threshold.toString())
        }
      assertThat(loaded.indexedBindingCacheThreshold).isEqualTo(threshold)
    }
  }

  @Test
  fun `programmatic options reject nonpositive indexed binding cache thresholds`() {
    for (threshold in listOf(0, -1)) {
      val message = "indexed-binding-cache-threshold must be a positive integer. Got '$threshold'."
      assertThrows<IllegalArgumentException> {
          MetroOptions(indexedBindingCacheThreshold = threshold)
        }
        .hasMessageThat()
        .isEqualTo(message)
      assertThrows<IllegalArgumentException> {
          MetroOptions.buildOptions { indexedBindingCacheThreshold = threshold }
        }
        .hasMessageThat()
        .isEqualTo(message)
    }
  }

  @Test
  fun `the CLI rejects invalid indexed binding cache thresholds`() {
    val processor = MetroCommandLineProcessor()
    val option = MetroOption.INDEXED_BINDING_CACHE_THRESHOLD.raw.cliOption
    for (input in listOf("0", "-1", "1.5")) {
      assertThrows<CliOptionProcessingException> {
          processor.processOption(option, input, createCompilerConfiguration())
        }
        .hasMessageThat()
        .contains("indexed-binding-cache-threshold must be a positive integer")
    }
  }

  @Test
  fun `empty SMAP workaround is disabled by default`() {
    assertThat(MetroOptions.buildOptions {}.fixEmptySmapRanges).isFalse()
    for (version in listOf("2.3.20", "2.4.20")) {
      assertThat(loadOptions(version).fixEmptySmapRanges).isFalse()
    }
  }

  @Test
  fun `empty SMAP workaround can be configured through raw compiler options`() {
    for (enabled in listOf(false, true)) {
      val options = MetroOptions.buildOptions {
        applyRawOption("fix-empty-smap-ranges", enabled.toString())
      }
      assertThat(options.fixEmptySmapRanges).isEqualTo(enabled)
      assertThat(options.toBuilder().build().fixEmptySmapRanges).isEqualTo(enabled)

      val loaded =
        loadOptions("2.4.20") {
          MetroOption.FIX_EMPTY_SMAP_RANGES.raw.put(this, enabled.toString())
        }
      assertThat(loaded.fixEmptySmapRanges).isEqualTo(enabled)
    }
  }

  @Test
  fun `function injection uses the configured inject annotations without an override`() {
    for (enabled in listOf(false, true)) {
      val options = MetroOptions.buildOptions {
        enableTopLevelFunctionInjection = enabled
        applyRawOption("custom-inject", "test/CustomInject")
      }

      assertThat(options.topLevelFunctionInjectAnnotations)
        .containsExactly(MetroClassIds.inject, ClassId.fromString("test/CustomInject"))
    }
  }

  @Test
  fun `function injection override replaces annotations only for functions`() {
    val options = MetroOptions.buildOptions {
      enableTopLevelFunctionInjection = true
      applyRawOptions(
        mapOf(
          "custom-inject" to "test/CustomInject",
          "function-inject-annotations-override" to "test/InjectFunction:test/OtherInjectFunction",
        ),
      )
    }

    assertThat(options.topLevelFunctionInjectAnnotations)
      .containsExactly(
        ClassId.fromString("test/InjectFunction"),
        ClassId.fromString("test/OtherInjectFunction"),
      )
    assertThat(options.injectAnnotations)
      .containsExactly(MetroClassIds.inject, ClassId.fromString("test/CustomInject"))
    assertThat(options.toBuilder().build().topLevelFunctionInjectAnnotations)
      .containsExactlyElementsIn(options.topLevelFunctionInjectAnnotations)
  }

  @Test
  fun `disabled function injection ignores the annotation override`() {
    val options = MetroOptions.buildOptions {
      enableTopLevelFunctionInjection = false
      applyRawOption("custom-inject", "test/CustomInject")
      applyRawOption("function-inject-annotations-override", "test/InjectFunction")
    }

    assertThat(options.topLevelFunctionInjectAnnotations)
      .containsExactly(MetroClassIds.inject, ClassId.fromString("test/CustomInject"))
  }

  @Test
  fun `empty function injection override disables function annotation discovery`() {
    val options = MetroOptions.buildOptions {
      enableTopLevelFunctionInjection = true
      applyRawOption("function-inject-annotations-override", "")
    }

    assertThat(options.topLevelFunctionInjectAnnotations).isEmpty()
    assertThat(options.toBuilder().build().topLevelFunctionInjectAnnotations).isEmpty()
    assertThat(options.injectAnnotations).containsExactly(MetroClassIds.inject)
  }

  @Test
  fun `redundant mirror defaults follow the Kotlin version`() {
    for (version in listOf("2.4.0", "2.4.10", "2.4.20-dev-6138", "2.4.20", "2.5.0-Beta1")) {
      assertThat(loadOptions(version).omitRedundantMirrors).isTrue()
      assertThat(loadOptions(version, isIde = true).omitRedundantMirrors).isTrue()
    }
    for (version in listOf("2.3.0", "2.3.21", "2.4.0-dev-2633", "2.4.0-Beta2", "2.4.0-RC3")) {
      assertThat(loadOptions(version).omitRedundantMirrors).isFalse()
      assertThat(loadOptions(version, isIde = true).omitRedundantMirrors).isFalse()
    }
  }

  @Test
  fun `unknown compiler versions preserve redundant mirrors by default`() {
    assertThat(loadOptions(null).omitRedundantMirrors).isFalse()
    assertThat(loadOptions(null, isIde = true).omitRedundantMirrors).isFalse()
  }

  @Test
  fun `explicit redundant mirror options override compiler defaults`() {
    for (version in listOf("2.3.21", "2.4.0", "2.4.20", null)) {
      for (enabled in listOf(false, true)) {
        val options =
          loadOptions(version) {
            MetroOption.OMIT_REDUNDANT_MIRRORS.raw.put(this, enabled.toString())
          }

        assertThat(options.omitRedundantMirrors).isEqualTo(enabled)
      }
    }
  }

  @Test
  fun `FIR contribution hint defaults follow compiler capabilities when option is absent`() {
    for (version in listOf("2.3.20-Beta1", "2.3.20-dev-6204", "2.3.21")) {
      assertThat(loadOptions(version).generateContributionHintsInFir).isTrue()
    }
    for (version in listOf("2.3.10", "2.3.20-dev-6203")) {
      assertThat(loadOptions(version).generateContributionHintsInFir).isFalse()
    }
  }

  @Test
  fun `FIR contribution hints default to FIR in IDE mode`() {
    for (version in listOf("2.3.20-ij253-87", "2.3.255-dev-255")) {
      assertThat(loadOptions(version, isIde = true).generateContributionHintsInFir).isTrue()
    }
  }

  @Test
  fun `explicit FIR contribution hint option overrides compiler default`() {
    val version = "2.3.21"
    val options =
      loadOptions(version) {
        MetroOption.GENERATE_CONTRIBUTION_HINTS_IN_FIR.raw.put(this, "false")
      }

    assertThat(options.generateContributionHintsInFir).isFalse()
    assertThat(validationErrors(version, options))
      .containsExactly(
        "generateContributionHintsInFir cannot be disabled when generateContributionHints is " +
          "enabled on Kotlin $version.",
      )
  }

  @Test
  fun `disabled contribution hints leave FIR hint generation disabled`() {
    val options =
      loadOptions("2.3.21") {
        MetroOption.GENERATE_CONTRIBUTION_HINTS.raw.put(this, "false")
      }

    assertThat(options.generateContributionHints).isFalse()
    assertThat(options.generateContributionHintsInFir).isFalse()
  }

  @Test
  fun `explicit FIR contribution hint option overrides IDE default`() {
    val options =
      loadOptions("2.3.20-ij253-87", isIde = true) {
        MetroOption.GENERATE_CONTRIBUTION_HINTS_IN_FIR.raw.put(this, "false")
      }

    assertThat(options.generateContributionHintsInFir).isFalse()
  }

  @Test
  fun `FIR contribution hints are required on supported compilers`() {
    for (version in listOf("2.3.20-Beta1", "2.3.20-dev-6204", "2.4.20-Beta2")) {
      assertThat(validationErrors(version))
        .containsExactly(
          "generateContributionHintsInFir cannot be disabled when generateContributionHints is " +
            "enabled on Kotlin $version.",
        )
    }
  }

  @Test
  fun `IR contribution hints remain valid before supported compiler boundaries`() {
    for (version in listOf("2.3.10", "2.3.20-dev-6203")) {
      assertThat(validationErrors(version)).isEmpty()
    }
  }

  @Test
  fun `supported compilers allow FIR hints or disabled hints`() {
    for (version in listOf("2.3.20-Beta1", "2.3.20-dev-6204")) {
      assertThat(validationErrors(version, generateContributionHintsInFir = true)).isEmpty()
      assertThat(
          validationErrors(
            version,
            generateContributionHints = false,
            generateContributionHintsInFir = false,
          ),
        )
        .isEmpty()
    }
  }

  private fun loadOptions(
    compilerVersion: String?,
    isIde: Boolean = false,
    configure: CompilerConfiguration.() -> Unit = {},
  ): MetroOptions {
    val version = compilerVersion?.let(::KotlinToolingVersion)
    val configuration = createCompilerConfiguration().apply(configure)
    return MetroOptions.load(configuration, version, isIde)
  }

  private fun validationErrors(
    compilerVersion: String,
    generateContributionHints: Boolean = true,
    generateContributionHintsInFir: Boolean = false,
  ): List<String> {
    val options = MetroOptions.buildOptions {
      this.generateContributionHints = generateContributionHints
      this.generateContributionHintsInFir = generateContributionHintsInFir
    }
    return validationErrors(compilerVersion, options)
  }

  private fun validationErrors(compilerVersion: String, options: MetroOptions): List<String> {
    val errors = mutableListOf<String>()
    val configuration = createCompilerConfiguration()

    val valid =
      options.validate(KotlinToolingVersion(compilerVersion), configuration) { error ->
        errors += error
      }

    assertThat(valid).isEqualTo(errors.isEmpty())
    return errors
  }

  private fun createCompilerConfiguration(): CompilerConfiguration {
    return with(compatContext) { createCompilerConfigurationCompat() }
  }
}
