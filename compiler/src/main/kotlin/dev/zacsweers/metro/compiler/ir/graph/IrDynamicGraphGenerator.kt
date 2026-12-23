// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.graph

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.NESTED_CLASS_BINARY_NAME_LIMIT
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.generatedNameIdentity
import dev.zacsweers.metro.compiler.hashSuffix
import dev.zacsweers.metro.compiler.ir.GraphProcessingScope
import dev.zacsweers.metro.compiler.ir.GraphToProcess
import dev.zacsweers.metro.compiler.ir.IrBindingContainerResolver
import dev.zacsweers.metro.compiler.ir.IrContributionMerger
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.addDeprecatedHiddenAnnotation
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.getAnnotation
import dev.zacsweers.metro.compiler.ir.getAnnotationStringValue
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.singleAbstractFunction
import dev.zacsweers.metro.compiler.ir.trackClassLookup
import dev.zacsweers.metro.compiler.ir.transformers.CallSiteContext
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.safeNestedSimpleName
import dev.zacsweers.metro.compiler.toSafeIdentifier
import dev.zacsweers.metro.compiler.tracing.TraceScope
import kotlin.io.path.Path
import org.jetbrains.kotlin.backend.common.serialization.cityHash64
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
import org.jetbrains.kotlin.name.JvmStandardClassIds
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
  // This generator belongs to one IR module. Its package names are seeded on first use.
  private val packageNameAllocators = mutableMapOf<FqName, NameAllocator>()

  // Keep implementations in the caller's file. A nested class can be package-private on the JVM.
  // https://github.com/ZacSweers/metro/issues/2324
  private data class CacheKey(
    val targetTypeKey: IrTypeKey,
    val containerKeys: Set<IrTypeKey>,
    val isFactory: Boolean,
    val callerFile: IrFile,
    // Inlined constructors must keep their owner when another caller appears in this file.
    val inlineOwner: IrDeclarationContainer?,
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
        inlineOwner =
          if (context.inInlineBody) {
            context.enclosingClass ?: context.file
          } else {
            null
          },
      )

    val graph =
      generatedClassesCache.getOrPut(cacheKey) {
        generateDynamicGraph(containerTypeKeys, cacheKey, context, sourceExpression)
      }

    // Inline calls run first. Ordinary callers in this file can reuse the first exported graph.
    if (context.inInlineBody) {
      generatedClassesCache.putIfAbsent(cacheKey.copy(inlineOwner = null), graph)
    }

    // Link the generated graph to each caller for incremental compilation.
    trackClassLookup(context.declaration, graph)
    return graph
  }

  context(traceScope: TraceScope)
  private fun generateDynamicGraph(
    containerTypeKeys: List<IrTypeKey>,
    cacheKey: CacheKey,
    context: CallSiteContext,
    sourceExpression: IrCall,
  ): IrClass {
    val targetType = cacheKey.targetTypeKey.originalType
    val rawType = targetType.rawType()
    // Get factory SAM function if this is a factory
    val creator =
      if (cacheKey.isFactory) {
        GraphFactoryMethod(rawType.singleAbstractFunction())
      } else {
        null
      }

    val supertype = creator?.returnType ?: targetType
    val targetClass = supertype.rawType()

    // Another inline call in this file can become the first caller in a later library build.
    // The transformer evaluates arguments in source order before matching the constructor.
    val sortedKeys = containerTypeKeys.sortedBy { it.identity.encoded }
    val constructorKeys =
      if (context.inInlineBody) {
        sortedKeys
      } else {
        containerTypeKeys
      }
    val (containerToAddTo, graphName) =
      allocateGraphName(targetClass.classIdOrFail, cacheKey, context.enclosingClass, sortedKeys)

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

    val storedParams = constructorKeys.mapIndexed { index, containerTypeKey ->
      SyntheticGraphParameter(
        name = "container$index",
        type = containerTypeKey.type,
        origin = Origins.DynamicContainerParam,
      )
    }

    val (newGraphAnno, graphImpl, factoryImpl) =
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
        containerTypeKeys = constructorKeys,
        factoryFunction = creator?.declaration,
        factoryImpl = factoryImpl,
        sourceExpression = sourceExpression,
      )

    graphs += GraphToProcess(graphImpl, newGraphAnno, graphImpl)

    return graphImpl
  }

  /** Keep the implementation in the caller's class when its nested helpers will fit. */
  private fun allocateGraphName(
    target: ClassId,
    key: CacheKey,
    owner: IrClass?,
    sortedKeys: List<IrTypeKey>,
  ): Pair<IrDeclarationContainer, Name> {
    // Cache identity includes generic arguments and ignores the order of the containers.
    val targetType = key.targetTypeKey.identity.encoded
    val containers = sortedKeys.map { it.identity.encoded }
    val base = toSafeIdentifier("Dynamic${target.shortClassName}Impl")

    // Private nested classes can keep their short names. They compile with their callers.
    if (owner != null && key.inlineOwner == null) {
      val types = listOf(targetType, key.isFactory) + containers
      val hint = owner.classIdOrFail.safeNestedSimpleName("${base}_${types.hashSuffix}", types)
      val nested = owner.availableNestedName(hint.asName())
      if (nested != null) {
        return owner to nested
      }
    }

    // A numbered suffix would depend on which file or inline caller the compiler saw first.
    val file = key.callerFile
    val scope =
      if (owner != null) {
        owner.classIdOrFail.asString()
      } else {
        // Header and full compilations can use different source roots.
        // Include an explicit JVM facade name to distinguish files with the same basename.
        generatedNameIdentity(
          Path(file.fileEntry.name).fileName.toString(),
          file.getAnnotation(JvmStandardClassIds.JVM_NAME)?.getAnnotationStringValue(),
        )
      }

    val identity =
      generatedNameIdentity(scope, targetType, key.isFactory.toString(), *containers.toTypedArray())
    val hash = identity.cityHash64().toHexString()
    val preferred = "${base}_$hash"
    if (owner != null && key.inlineOwner != null) {
      val nested = owner.availableNestedName(preferred.asName())
      if (nested != null) {
        return owner to nested
      }
    }

    val name =
      if (preferred.length <= NESTED_CLASS_BINARY_NAME_LIMIT) {
        preferred
      } else {
        "Dynamic_$hash"
      }

    return file to packageAllocator(file).newName(name).asName()
  }

  /** Reserve source classes once per module before adding any file-level implementations. */
  private fun packageAllocator(caller: IrFile): NameAllocator {
    if (packageNameAllocators.isEmpty()) {
      for (file in caller.module.files) {
        val allocator =
          packageNameAllocators.getOrPut(file.packageFqName) {
            NameAllocator(mode = NameAllocator.Mode.COUNT)
          }

        for (declaration in file.declarations.filterIsInstance<IrClass>()) {
          allocator.reserveName(declaration.name.asString())
        }
      }
    }

    return packageNameAllocators.getValue(caller.packageFqName)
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
