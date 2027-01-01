// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.PLUGIN_ID
import dev.zacsweers.metro.compiler.fir.generators.contributionHintBindingScope
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.addAnnotationCompat
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.buildAnnotation
import dev.zacsweers.metro.compiler.ir.builtinsFinderCompat
import dev.zacsweers.metro.compiler.ir.contributionSourceFunction
import dev.zacsweers.metro.compiler.ir.lookupClass
import dev.zacsweers.metro.compiler.ir.originClassId
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.scopeOrNull
import dev.zacsweers.metro.compiler.ir.stubExpressionBody
import dev.zacsweers.metro.compiler.ir.trackContributionHint
import dev.zacsweers.metro.compiler.ir.usesContributionProviderPath
import dev.zacsweers.metro.compiler.mapNotNullToSet
import dev.zacsweers.metro.compiler.scopeHintFunctionName
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.util.NaiveSourceBasedFileEntryImpl
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.file
import org.jetbrains.kotlin.ir.util.fileOrNull
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.load.kotlin.PackagePartClassUtils
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.JvmStandardClassIds
import org.jetbrains.kotlin.platform.jvm.isJvm
import org.jetbrains.kotlin.platform.konan.isNative

/**
 * A transformer that generates hint marker functions for _downstream_ compilations. This handles
 * both scoped @Inject classes and classes with contributing annotations. See [HintGenerator] for
 * more details about hint specifics.
 */
// NOTE this doesn't have logic for generating hints for top-level providers since this IR impl will
// go away
@Inject
@SingleIn(IrScope::class)
internal class ContributionHintIrTransformer(
  context: IrMetroContext,
  private val hintGenerator: HintGenerator,
) : IrMetroContext by context {

  // Published hints and local incremental compilation markers both need stub bodies in IR.
  fun visitFunction(declaration: IrSimpleFunction) {
    if (declaration.origin == Origins.ContributionHint) {
      declaration.apply { body = stubExpressionBody() }
      writeContributionProviderContainer(declaration)
      prepareHintFile(declaration)
    }
  }

  /**
   * Links FIR-generated hints to their contributing source for incremental compilation. JVM hints
   * use the source path and retain their unique facade names. Clearing the plugin-file marker lets
   * JVM output tracking use that source as the owner. Native hints use unique sibling paths so
   * their file caches remain distinct. Hints for synthetic sources keep their FIR file entries. The
   * original FIR file keeps its metadata and symbols. This works around
   * https://youtrack.jetbrains.com/issue/KT-90002.
   */
  private fun prepareHintFile(hint: IrSimpleFunction) {
    val file = hint.file
    val contributingClass = hint.regularParameters.single().type.classOrFail.owner
    val sourceFunction = contributingClass.contributionSourceFunction()
    val contributingFileEntry = contributingClass.fileOrNull?.fileEntry ?: return
    val sourceClass =
      if (sourceFunction != null || Path(contributingFileEntry.name).isAbsolute) {
        contributingClass
      } else {
        // Synthetic declarations use their origin's source file for output tracking.
        val originClassId = contributingClass.originClassId() ?: return
        hint.lookupClass(originClassId)?.owner ?: return
      }

    val sourceFileEntry = (sourceFunction ?: sourceClass).fileOrNull?.fileEntry ?: return
    val sourcePath = Path(sourceFileEntry.name)
    if (!sourcePath.isAbsolute) {
      return
    }

    val hintFile = Path(file.fileEntry.name)
    val hintFileName = hintFile.fileName.toString()
    val platform = pluginContext.platform
    if (platform.isJvm()) {
      file.fileEntry = NaiveSourceBasedFileEntryImpl(sourceFileEntry.name)
      with(compatContext) { file.clearTopLevelPluginFileMarkerCompat() }
      val jvmNameConstructor =
        builtinsFinderCompat()
          .findClass(ClassId.topLevel(JvmStandardClassIds.JVM_NAME))!!
          .owner
          .primaryConstructor!!

      val jvmNameAnnotation =
        with(pluginContext) {
          buildAnnotation(hint.symbol, jvmNameConstructor.symbol) { annotation ->
            annotation.arguments[0] =
              irString(PackagePartClassUtils.getFilePartShortName(hintFileName))
          }
        }
      file.addAnnotationCompat(jvmNameAnnotation)
    } else {
      if (platform.isNative()) {
        val hintPath = sourcePath.parent.resolve(hintFileName).absolutePathString()
        file.fileEntry = NaiveSourceBasedFileEntryImpl(hintPath)
      } else if (!hintFile.isAbsolute) {
        // JS and Wasm use relative paths for generated files. Kotlin's IC caches reject them.
        return
      }

      trackContributionHint(hint, sourceClass, sourceFunction)
    }
  }

  private fun writeContributionProviderContainer(hint: IrSimpleFunction) {
    // FIR cannot name an IR-only container in the hint's parameter. Publish the producer's
    // exact container ID using the binding scope that FIR resolved for this hint.
    val scope = hint.contributionHintBindingScope ?: return
    val contributingClass = hint.regularParameters.single().type.classOrFail.owner
    val containerClassId = contributingClass.contributionContainerId(scope)
    metadataDeclarationRegistrarCompat.addCustomMetadataExtension(
      hint,
      PLUGIN_ID,
      containerClassId.asString().encodeToByteArray(),
    )
  }

  fun visitClass(declaration: IrClass) {
    if (
      declaration.origin == Origins.ContributionProviderHolderDeclaration ||
        declaration.origin == Origins.MetroContributionClassDeclaration
    ) {
      return
    }

    // Don't generate hints for non-public APIs
    // Internal is allowed for friend paths
    if (
      !declaration.visibility.isPublicAPI &&
        declaration.visibility != DescriptorVisibilities.INTERNAL
    ) {
      return
    }

    val contributions =
      declaration.annotationsIn(metroSymbols.classIds.allContributesAnnotations).toList()

    val contributionScopes = contributions.mapNotNullToSet { it.scopeOrNull() }
    val useContributionProviderPath =
      declaration.usesContributionProviderPath(options, metroSymbols.classIds)

    for (contributionScope in contributionScopes) {
      // Contribution-provider mode advertises the generated binding container, not the original
      // contributing class. The original class is still passed separately for hint file metadata.
      val sourceClass =
        if (useContributionProviderPath) {
          declaration.contributionProviderContainer(contributionScope) ?: continue
        } else {
          declaration
        }
      hintGenerator.generateHint(
        sourceClass = sourceClass,
        hintName = contributionScope.scopeHintFunctionName(),
        metadataSourceClass = declaration,
      )
    }
  }

  private fun IrClass.contributionProviderContainer(scope: ClassId): IrClass? {
    val containerClassId = contributionContainerId(scope)
    val holderClassId = containerClassId.outerClassId ?: return null
    val holder =
      file.declarations.filterIsInstance<IrClass>().firstOrNull {
        it.classIdOrFail == holderClassId
      } ?: return null
    return holder.nestedClasses.firstOrNull { it.classIdOrFail == containerClassId }
  }
}
