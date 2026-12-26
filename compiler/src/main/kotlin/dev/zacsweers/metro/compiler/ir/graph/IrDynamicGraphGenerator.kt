// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.hashSuffix
import dev.zacsweers.metro.compiler.ir.GraphProcessingScope
import dev.zacsweers.metro.compiler.ir.GraphToProcess
import dev.zacsweers.metro.compiler.ir.IrBindingContainerResolver
import dev.zacsweers.metro.compiler.ir.IrContributionMerger
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.addDeprecatedHiddenAnnotation
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.singleAbstractFunction
import dev.zacsweers.metro.compiler.ir.trackClassLookup
import dev.zacsweers.metro.compiler.ir.transformers.CallSiteContext
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.tracing.TraceScope
import kotlin.io.path.Path
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationContainer
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

@Inject
@SingleIn(GraphProcessingScope::class)
internal class IrDynamicGraphGenerator(
  metroContext: IrMetroContext,
  private val bindingContainerResolver: IrBindingContainerResolver,
  private val contributionMerger: IrContributionMerger,
) : IrMetroContext by metroContext {

  private val graphs = mutableListOf<GraphToProcess>()

  val generatedGraphs: List<GraphToProcess>
    get() = graphs

  private val generatedClassesCache = mutableMapOf<CacheKey, IrClass>()
  private val classNameAllocators = mutableMapOf<IrDeclarationContainer, NameAllocator>()
  // This generator belongs to one IR module. Its package names are seeded on first use.
  private val packageNameAllocators = mutableMapOf<FqName, NameAllocator>()

  // callerFile keys the cache so call sites in different files/packages don't share an impl and end
  // up referencing another file's package-private nested class.
  // https://github.com/ZacSweers/metro/issues/2324
  private data class CacheKey(
    val targetTypeKey: IrTypeKey,
    val containerKeys: Set<IrTypeKey>,
    val isFactory: Boolean,
    val callerFile: IrFile,
  )

  context(traceScope: TraceScope)
  fun getOrBuildDynamicGraph(
    targetType: IrType,
    containerTypeKeys: List<IrTypeKey>,
    isFactory: Boolean,
    context: CallSiteContext,
    sourceExpression: IrCall,
  ): IrClass {
    val cacheKey =
      CacheKey(
        targetTypeKey = IrTypeKey(targetType),
        containerKeys = containerTypeKeys.toSet(),
        isFactory = isFactory,
        callerFile = context.file,
      )

    return generatedClassesCache
      .getOrPut(cacheKey) {
        generateDynamicGraph(
          targetType = targetType,
          containerTypeKeys = containerTypeKeys,
          cacheKey = cacheKey,
          isFactory = isFactory,
          context = context,
          sourceExpression = sourceExpression,
        )
      }
      .also {
        // link for IC
        trackClassLookup(context.declaration, it)
      }
  }

  context(traceScope: TraceScope)
  private fun generateDynamicGraph(
    targetType: IrType,
    containerTypeKeys: List<IrTypeKey>,
    cacheKey: CacheKey,
    isFactory: Boolean,
    context: CallSiteContext,
    sourceExpression: IrCall,
  ): IrClass {
    val rawType = targetType.rawType()
    // Get factory SAM function if this is a factory
    val creator =
      if (isFactory) {
        GraphFactoryMethod(rawType.singleAbstractFunction())
      } else {
        null
      }

    val supertype = creator?.returnType ?: targetType
    val targetClass = supertype.rawType()

    // Add the generated class as a nested class in the call site's parent class,
    // or as a file-level class if no parent exists
    val containerToAddTo: IrDeclarationContainer = context.enclosingClass ?: context.file

    val graphName =
      allocateGraphName(targetClass.classIdOrFail, cacheKey, containerToAddTo, context.inInlineBody)

    // Get the target graph's @DependencyGraph annotation
    val targetGraphAnno =
      targetClass.annotationsIn(metroSymbols.classIds.dependencyGraphAnnotations).firstOrNull()
        ?: reportCompilerBug("Expected @DependencyGraph on ${targetClass.kotlinFqName}")

    val syntheticGraphGenerator =
      SyntheticGraphGenerator(
        metroContext = metroContext,
        contributionMerger = contributionMerger,
        bindingContainerResolver = bindingContainerResolver,
        sourceAnnotation = targetGraphAnno,
        parentGraph = null,
        originDeclaration = context.declaration,
        containerToAddTo = containerToAddTo,
        traceScope = traceScope,
      )

    val storedParams = containerTypeKeys.mapIndexed { index, containerTypeKey ->
      SyntheticGraphParameter(
        name = "container$index",
        type = containerTypeKey.type,
        origin = Origins.DynamicContainerParam,
      )
    }

    val (newGraphAnno = graphAnno, graphImpl, factoryImpl) =
      syntheticGraphGenerator.generateImpl(
        name = graphName,
        origin = Origins.GeneratedDynamicGraph,
        supertype = supertype,
        creatorFunction = creator,
        storedParams = storedParams,
      )

    if (context.inInlineBody) {
      // The consumer invokes this constructor after inlining the call across module boundaries.
      graphImpl.visibility = DescriptorVisibilities.PUBLIC
      graphImpl.addDeprecatedHiddenAnnotation()
      factoryImpl?.visibility = DescriptorVisibilities.PUBLIC
    }

    graphImpl.generatedDynamicGraphData =
      GeneratedDynamicGraphData(
        containerTypeKeys = containerTypeKeys,
        factoryFunction = creator?.declaration,
        factoryImpl = factoryImpl,
        sourceExpression = sourceExpression,
      )

    graphs += GraphToProcess(graphImpl, newGraphAnno, graphImpl)

    return graphImpl
  }

  /** Uses complete types for stable names and handles collisions within each class or package. */
  private fun allocateGraphName(
    targetGraphClassId: ClassId,
    cacheKey: CacheKey,
    containerToAddTo: IrDeclarationContainer,
    inInlineBody: Boolean,
  ): Name {
    // Set-based cache identity is order-independent. Generic arguments and the target factory
    // type participate in the name hash as well.
    val hash =
      buildList<Any> {
          add(cacheKey.targetTypeKey.identity.encoded)
          add(cacheKey.isFactory)
          addAll(cacheKey.containerKeys.map { it.identity.encoded }.sorted())
          // Include the file to keep sibling impl names stable when their traversal order changes.
          if (containerToAddTo is IrFile) {
            // Header and full compilations can use different absolute source roots.
            val path = containerToAddTo.fileEntry.name
            if (inInlineBody) {
              add(Path(path).fileName.toString())
            } else {
              add(path)
            }
          }
        }
        .hashSuffix

    val targetSimpleName = targetGraphClassId.shortClassName.asString()
    val allocator =
      if (containerToAddTo is IrFile) {
        // Sibling files share a package namespace. One module pass reserves their class names;
        // the shared allocator also handles file-name hash collisions such as Aa.kt and BB.kt.
        if (packageNameAllocators.isEmpty()) {
          for (file in containerToAddTo.module.files) {
            val packageAllocator =
              packageNameAllocators.getOrPut(file.packageFqName) {
                NameAllocator(mode = NameAllocator.Mode.COUNT)
              }
            for (declaration in file.declarations.filterIsInstance<IrClass>()) {
              packageAllocator.reserveName(declaration.name.asString())
            }
          }
        }
        packageNameAllocators.getValue(containerToAddTo.packageFqName)
      } else {
        classNameAllocators.getOrPut(containerToAddTo) {
          NameAllocator(mode = NameAllocator.Mode.COUNT).apply {
            for (declaration in containerToAddTo.declarations.filterIsInstance<IrClass>()) {
              reserveName(declaration.name.asString())
            }
          }
        }
      }
    return allocator.newName("Dynamic${targetSimpleName}Impl_${hash}").asName()
  }
}

/** Keeps the constructor layout so calls sharing an implementation can reorder their arguments. */
internal class GeneratedDynamicGraphData(
  val containerTypeKeys: List<IrTypeKey>,
  val factoryFunction: IrSimpleFunction?,
  val factoryImpl: IrClass? = null,
  val sourceExpression: IrCall? = null,
)

// Extension property to store generated dynamic graph data
internal var IrClass.generatedDynamicGraphData: GeneratedDynamicGraphData? by
  irAttribute(copyByDefault = false)
