// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.symbols

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.MetroHints
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.extensionReceiverParameterCompat
import dev.zacsweers.metro.compiler.ir.requireSimpleFunction
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.symbols.Symbols.FqNames.kotlinCollectionsPackageFqn
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.declarations.IrEnumEntry
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrPackageFragment
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.symbols.IrFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.companionObject
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.getPropertyGetter
import org.jetbrains.kotlin.ir.util.hasShape
import org.jetbrains.kotlin.ir.util.kotlinPackageFqn
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.JsStandardClassIds
import org.jetbrains.kotlin.name.JvmStandardClassIds
import org.jetbrains.kotlin.name.StandardClassIds

@SingleIn(IrScope::class)
@Inject
internal class Symbols(
  private val moduleFragment: IrModuleFragment,
  val pluginContext: IrPluginContext,
  private val compatContext: CompatContext,
  private val builtinsFinder: CompatContext.DeclarationFinderCompat,
  val classIds: dev.zacsweers.metro.compiler.ClassIds,
  val options: MetroOptions,
) {
  object StringNames {
    const val ADDITIONAL_SCOPES = "additionalScopes"
    const val ASSISTED = "Assisted"
    const val AS_DAGGER_INTERNAL_PROVIDER = "asDaggerInternalProvider"
    const val AS_DAGGER_MEMBERS_INJECTOR = "asDaggerMembersInjector"
    const val AS_GUICE_MEMBERS_INJECTOR = "asGuiceMembersInjector"
    const val AS_GUICE_PROVIDER = "asGuiceProvider"
    const val AS_JAKARTA_PROVIDER = "asJakartaProvider"
    const val AS_JAVAX_PROVIDER = "asJavaxProvider"
    const val AS_METRO_MEMBERS_INJECTOR = "asMetroMembersInjector"
    const val AS_METRO_PROVIDER = "asMetroProvider"
    const val BINDING = "binding"
    const val BOUND_TYPE = "boundType"
    const val COMPOSABLE = "Composable"
    const val CONTEXT = "context"
    const val CONTRIBUTED = "contributed"
    const val CONTRIBUTION_PROVIDER_ORIGIN_CONTEXT = "contribution_provider"
    const val CREATE = "create"
    const val CREATE_FACTORY_PROVIDER = "createFactoryProvider"
    const val CREATE_GRAPH = "createGraph"
    const val CREATE_GRAPH_FACTORY = "createGraphFactory"
    const val CREATE_DYNAMIC_GRAPH = "createDynamicGraph"
    const val CREATE_DYNAMIC_GRAPH_FACTORY = "createDynamicGraphFactory"
    const val ELEMENTS_INTO_SET = "ElementsIntoSet"
    const val ERROR = "error"
    const val EXCLUDE = "exclude" // Anvil
    const val EXCLUDES = "excludes"
    const val EXTENDS = "Extends"
    const val FACTORY = "factory"
    const val GET = "get"
    const val GRAPH = "graph"
    const val IGNORE_QUALIFIER = "ignoreQualifier"
    const val INCLUDES = "Includes"
    const val INJECT = "Inject"
    const val INJECTED_FUNCTION_CLASS = "InjectedFunctionClass"
    const val INJECT_MEMBERS = "injectMembers"
    const val INTO_MAP = "IntoMap"
    const val INTO_SET = "IntoSet"
    const val IMPL = "Impl"
    const val INVOKE = "invoke"
    const val MULTIBINDING = "multibinding"
    const val METRO_CONTRIBUTION_NAME_PREFIX = "MetroContribution"
    const val METRO_FACTORY = "MetroFactory"
    const val METRO_HINTS_PACKAGE = MetroHints.PACKAGE_NAME
    // Weird but here to defeat shadow jar
    val METRO_RUNTIME_PACKAGE = listOf("dev", "zacsweers", "metro").joinToString(".")
    val METRO_RUNTIME_INTERNAL_PACKAGE = "${METRO_RUNTIME_PACKAGE}.internal"
    const val DECLARATION_MIRROR = "declarationMirror"
    const val NEW_INSTANCE = "newInstance"
    const val NON_RESTARTABLE_COMPOSABLE = "NonRestartableComposable"
    const val PRIORITY = "priority"
    const val PROVIDER = "provider"
    const val PROVIDES = "Provides"
    const val CALLABLE_METADATA = "CallableMetadata"
    const val RANK = "rank"
    const val REPLACES = "replaces"
    const val SCOPE = "scope"
    const val SINGLE_IN = "SingleIn"
    const val STABLE = "Stable"
  }

  object FqNames {
    // Weird but here to defeat shadow jar
    val androidxTracing = FqName(listOf("androidx", "tracing").joinToString("."))
    val composeRuntime = FqName("androidx.compose.runtime")
    val javaUtil = FqName("java.util")
    val kotlinCollectionsPackageFqn = StandardClassIds.BASE_COLLECTIONS_PACKAGE
    val metroHintsPackage = MetroHints.packageFqName
    val metroRuntimeInternalPackage = FqName(StringNames.METRO_RUNTIME_INTERNAL_PACKAGE)
    val metroRuntimePackage = FqName(StringNames.METRO_RUNTIME_PACKAGE)
    val metroTraceInternalPackage = FqName("dev.zacsweers.metro.trace.internal")
    val GraphFactoryInvokeFunctionMarkerClass =
      metroRuntimeInternalPackage.child("GraphFactoryInvokeFunctionMarker".asName())
    val CallableMetadataClass =
      metroRuntimeInternalPackage.child(StringNames.CALLABLE_METADATA.asName())
    val MetroContribution = MetroClassIds.metroContribution.asSingleFqName()

    fun scopeHint(scopeClassId: ClassId): FqName {
      return CallableIds.scopeHint(scopeClassId).asSingleFqName()
    }
  }

  object CallableIds {
    fun scopeHint(scopeClassId: ClassId): CallableId {
      return MetroHints.hintCallableId(scopeClassId)
    }

    fun scopedInjectClassHint(scopeAnnotation: IrAnnotation): CallableId {
      return CallableId(
        FqNames.metroHintsPackage,
        ("scopedInjectClassHintFor" + scopeAnnotation.hashCode()).asName(),
      )
    }
  }

  object ClassIds {
    val Composable = ClassId(FqNames.composeRuntime, StringNames.COMPOSABLE.asName())
    val ExposeImplBinding = MetroClassIds.exposeImplBinding
    val HiddenFromObjC = ClassId(FqName("kotlin.native"), "HiddenFromObjC".asName())
    val GraphFactoryInvokeFunctionMarkerClass =
      ClassId(FqNames.metroRuntimeInternalPackage, "GraphFactoryInvokeFunctionMarker".asName())
    val HasMemberInjections = MetroClassIds.hasMemberInjections
    val JavaOptional = ClassId(FqNames.javaUtil, Names.Optional)
    val JavaLangClass = ClassId(FqName("java.lang"), "Class".asName())
    val JvmField = JvmStandardClassIds.Annotations.JvmField
    val JvmStatic = JvmStandardClassIds.Annotations.JvmStatic
    val JsStatic = JsStandardClassIds.Annotations.JsStatic
    val Lazy = MetroClassIds.lazy
    val MembersInjector = ClassId(FqNames.metroRuntimePackage, Names.membersInjector)
    val MultibindingElement = MetroClassIds.multibindingElement
    val NonRestartableComposable =
      ClassId(FqNames.composeRuntime, StringNames.NON_RESTARTABLE_COMPOSABLE.asName())
    val CallableMetadata =
      ClassId(FqNames.metroRuntimeInternalPackage, StringNames.CALLABLE_METADATA.asName())
    val ComptimeOnly = ClassId(FqNames.metroRuntimeInternalPackage, "ComptimeOnly".asName())
    val ByteFactory = ClassId(FqNames.metroRuntimeInternalPackage, "ByteFactory".asName())
    val ShortFactory = ClassId(FqNames.metroRuntimeInternalPackage, "ShortFactory".asName())
    val IntFactory = ClassId(FqNames.metroRuntimeInternalPackage, "IntFactory".asName())
    val LongFactory = ClassId(FqNames.metroRuntimeInternalPackage, "LongFactory".asName())
    val BooleanFactory = ClassId(FqNames.metroRuntimeInternalPackage, "BooleanFactory".asName())
    val CharFactory = ClassId(FqNames.metroRuntimeInternalPackage, "CharFactory".asName())
    val FloatFactory = ClassId(FqNames.metroRuntimeInternalPackage, "FloatFactory".asName())
    val DoubleFactory = ClassId(FqNames.metroRuntimeInternalPackage, "DoubleFactory".asName())
    val Stable = ClassId(FqNames.composeRuntime, StringNames.STABLE.asName())
    val Throws = ClassId(StandardClassIds.BASE_KOTLIN_PACKAGE, "Throws".asName())
    val IllegalStateException =
      ClassId(StandardClassIds.BASE_KOTLIN_PACKAGE, "IllegalStateException".asName())
    val graphExtension = MetroClassIds.graphExtension
    val graphExtensionFactory = MetroClassIds.graphExtensionFactory
    val metroAssisted = MetroClassIds.assisted
    val metroAssistedMarker =
      ClassId(FqNames.metroRuntimeInternalPackage, "AssistedMarker".asName())
    val metroBinds = MetroClassIds.binds
    val metroContribution = MetroClassIds.metroContribution
    val metroFactory = ClassId(FqNames.metroRuntimeInternalPackage, Names.FactoryClass)
    val metroSuspendFactory =
      ClassId(FqNames.metroRuntimeInternalPackage, Names.SuspendFactoryClass)
    val metroIncludes = MetroClassIds.includes
    val metroInject = MetroClassIds.inject
    val metroInjectedFunctionClass =
      ClassId(FqNames.metroRuntimeInternalPackage, StringNames.INJECTED_FUNCTION_CLASS.asName())
    val metroIntoMap = MetroClassIds.intoMap
    val metroIntoSet = MetroClassIds.intoSet
    val metroImplMarker = ClassId(FqNames.metroRuntimeInternalPackage, "MetroImplMarker".asName())
    val mergeContributionsInIr =
      ClassId(FqNames.metroRuntimePackage, "MergeContributionsInIr".asName())
    val irOnlyFactories = ClassId(FqNames.metroRuntimeInternalPackage, "IROnlyFactories".asName())
    val metroOrigin = MetroClassIds.origin
    val metroProvider = MetroClassIds.provider
    val metroSuspendProvider = MetroClassIds.suspendProvider
    val metroSuspendLazy = MetroClassIds.suspendLazy
    val metroSyncSuspendProvider =
      ClassId(FqNames.metroRuntimeInternalPackage, "SyncSuspendProvider".asName())
    val metroProvides = MetroClassIds.provides
    val metroSingleIn = MetroClassIds.singleIn
    val metroInstanceFactory =
      ClassId(FqNames.metroRuntimeInternalPackage, "InstanceFactory".asName())
    val metroTraceContext = ClassId(FqNames.metroTraceInternalPackage, "MetroTraceContext".asName())
    val tracer = ClassId(FqNames.androidxTracing, "Tracer".asName())
    val tracedMembersInjector =
      ClassId(FqNames.metroTraceInternalPackage, "TracedMembersInjector".asName())
    val tracedProvider = ClassId(FqNames.metroTraceInternalPackage, "TracedProvider".asName())
    val tracedSuspendProvider =
      ClassId(FqNames.metroTraceInternalPackage, "TracedSuspendProvider".asName())

    val function0 = MetroClassIds.function0
    val suspendFunction0 = MetroClassIds.suspendFunction0

    val commonMetroProviders by lazy {
      setOf(metroProvider, metroFactory, metroSuspendFactory, metroInstanceFactory)
    }
  }

  object Names {
    val Assisted = StringNames.ASSISTED.asName()
    val Binds = "Binds".asName()
    val BindsMirrorClass = "BindsMirror".asName()
    val DefaultBinding = "DefaultBinding".asName()
    val DefaultBindingMirrorClass = "DefaultBindingMirror".asName()
    val Container = "Container".asName()
    val FactoryClass = "Factory".asName()
    val SuspendFactoryClass = "SuspendFactory".asName()
    val MetroContributionNamePrefix = StringNames.METRO_CONTRIBUTION_NAME_PREFIX.asName()
    val MetroFactory = StringNames.METRO_FACTORY.asName()
    val Impl = StringNames.IMPL.asName()
    val MetroMembersInjector = "MetroMembersInjector".asName()
    val Optional = "Optional".asName()
    val ProviderClass = "Provider".asName()
    val SuspendProviderClass = "SuspendProvider".asName()
    val Provides = StringNames.PROVIDES.asName()
    val additionalScopes = StringNames.ADDITIONAL_SCOPES.asName()
    val asContribution = "asContribution".asName()
    val binding = StringNames.BINDING.asName()
    val bindingContainers = "bindingContainers".asName()
    val builder = "builder".asName()
    val boundType = StringNames.BOUND_TYPE.asName()
    val context = StringNames.CONTEXT.asName()
    val contributed = StringNames.CONTRIBUTED.asName()
    val create = StringNames.CREATE.asName()
    val createFactoryProvider = StringNames.CREATE_FACTORY_PROVIDER.asName()
    val createGraph = StringNames.CREATE_GRAPH.asName()
    val createGraphFactory = StringNames.CREATE_GRAPH_FACTORY.asName()
    val createDynamicGraph = StringNames.CREATE_DYNAMIC_GRAPH.asName()
    val createDynamicGraphFactory = StringNames.CREATE_DYNAMIC_GRAPH_FACTORY.asName()
    val defaultBindingFunction = "defaultBinding".asName()
    val delegateFactory = "delegateFactory".asName()
    val error = StringNames.ERROR.asName()
    val exclude = StringNames.EXCLUDE.asName()
    val excludes = StringNames.EXCLUDES.asName()
    val factory = StringNames.FACTORY.asName()
    val graph = StringNames.GRAPH.asName()
    val ignoreQualifier = StringNames.IGNORE_QUALIFIER.asName()
    val includes = "includes".asName()
    val injectMembers = StringNames.INJECT_MEMBERS.asName()
    val instance = "instance".asName()
    val invoke = StringNames.INVOKE.asName()
    val membersInjector = "MembersInjector".asName()
    val declarationMirror = StringNames.DECLARATION_MIRROR.asName()
    val multibinding = StringNames.MULTIBINDING.asName()
    val modules = "modules".asName()
    val newInstance = StringNames.NEW_INSTANCE.asName()
    val priority = StringNames.PRIORITY.asName()
    val provider = StringNames.PROVIDER.asName()
    val rank = StringNames.RANK.asName()
    val receiver = "receiver".asName()
    val replaces = StringNames.REPLACES.asName()
    val subcomponents = "subcomponents".asName()
    val scope = StringNames.SCOPE.asName()
    val unwrapValue = "unwrapValue".asName()
    val implicitClassKey = "implicitClassKey".asName()
  }

  private val metroRuntime: IrPackageFragment by lazy {
    moduleFragment.createPackage(StringNames.METRO_RUNTIME_PACKAGE, compatContext)
  }
  private val metroRuntimeInternal: IrPackageFragment by lazy {
    moduleFragment.createPackage(StringNames.METRO_RUNTIME_INTERNAL_PACKAGE, compatContext)
  }
  private val stdlib: IrPackageFragment by lazy {
    moduleFragment.createPackage(kotlinPackageFqn.asString(), compatContext)
  }
  private val stdlibCollections: IrPackageFragment by lazy {
    moduleFragment.createPackage(kotlinCollectionsPackageFqn.asString(), compatContext)
  }

  /** Getter for the `kotlin.jvm.java` extension property on `KClass<T>` -> `Class<T>`. */
  val kClassJavaPropertyGetter: IrSimpleFunctionSymbol? by lazy {
    builtinsFinder
      .findProperties(CallableId(FqName("kotlin.jvm"), "java".asName()))
      .firstOrNull()
      ?.owner
      ?.getter
      ?.symbol
  }

  val mapEntryClassSymbol: IrClassSymbol by lazy {
    builtinsFinder.findClass(StandardClassIds.MapEntry)!!
  }

  /** `kotlin.collections.mapKeys` extension function for Map. */
  val mapKeysFunction: IrSimpleFunctionSymbol by lazy {
    builtinsFinder
      .findFunctions(CallableId(kotlinCollectionsPackageFqn, "mapKeys".asName()))
      .first()
  }

  /** Getter for the `key` property on `Map.Entry`. */
  val mapEntryKeyGetter: IrSimpleFunctionSymbol by lazy {
    val mapEntryClassId = StandardClassIds.Map.createNestedClassId("Entry".asName())
    builtinsFinder
      .findProperties(CallableId(mapEntryClassId, "key".asName()))
      .first()
      .owner
      .getter!!
      .symbol
  }

  val metroFrameworkSymbols = MetroFrameworkSymbols(metroRuntimeInternal, builtinsFinder)

  private val daggerSymbols: DaggerSymbols?

  fun requireDaggerSymbols(): DaggerSymbols =
    daggerSymbols ?: reportCompilerBug("Dagger symbols are not available!")

  var guiceSymbols: GuiceSymbols? = null
    private set

  fun requireGuiceSymbols(): GuiceSymbols =
    guiceSymbols ?: reportCompilerBug("Guice symbols are not available!")

  val providerTypeConverter: ProviderTypeConverter

  init {
    val frameworks = mutableListOf<ProviderFramework>()
    val metroProviderFramework =
      MetroProviderFramework(metroFrameworkSymbols, options.enableFunctionProviders)
    // Metro is always first (canonical representation)
    frameworks.add(metroProviderFramework)

    var jakartaSymbolsAdded = false

    daggerSymbols =
      if (options.enableDaggerRuntimeInterop) {
        DaggerSymbols(moduleFragment, compatContext, builtinsFinder).also { daggerSymbols ->
          val javaxSymbols =
            JavaxSymbols(moduleFragment, compatContext, builtinsFinder, daggerSymbols)
          val jakartaSymbols =
            JakartaSymbols(moduleFragment, compatContext, builtinsFinder, daggerSymbols)
          val javaxFramework = JavaxProviderFramework(javaxSymbols).also { frameworks += it }
          val jakartaFramework = JakartaProviderFramework(jakartaSymbols).also { frameworks += it }
          frameworks +=
            DaggerProviderFramework(daggerSymbols, listOf(javaxFramework, jakartaFramework))
          jakartaSymbolsAdded = true
          daggerSymbols.jakartaSymbols = jakartaSymbols
        }
      } else {
        null
      }

    guiceSymbols =
      if (options.enableGuiceRuntimeInterop) {
        GuiceSymbols(moduleFragment, compatContext, builtinsFinder, metroFrameworkSymbols).also {
          guiceSymbols ->
          // Guice dropped javax in 7.x, so we only need jakarta
          val jakartaFramework =
            if (!jakartaSymbolsAdded) {
              val jakartaSymbols =
                JakartaSymbols(moduleFragment, compatContext, builtinsFinder, guiceSymbols)
              JakartaProviderFramework(jakartaSymbols).also { frameworks += it }
            } else {
              // Reuse the already-added jakarta framework (from Dagger)
              frameworks.filterIsInstance<JakartaProviderFramework>().first()
            }
          frameworks += GuiceProviderFramework(guiceSymbols, listOf(jakartaFramework))
        }
      } else {
        null
      }

    providerTypeConverter = ProviderTypeConverter(metroProviderFramework, frameworks)
  }

  fun providerSymbolsFor(type: IrType?): FrameworkSymbols {
    val classId = type?.classOrNull?.owner?.classId ?: return metroFrameworkSymbols

    // Check Dagger interop
    if (options.enableDaggerRuntimeInterop) {
      val daggerSymbols = requireDaggerSymbols()
      if (classId in daggerSymbols.primitives) {
        return daggerSymbols
      }
    }

    // Check Guice interop
    if (options.enableGuiceRuntimeInterop) {
      val guiceSymbols = requireGuiceSymbols()
      if (classId in guiceSymbols.primitives) {
        return guiceSymbols
      }
    }

    return metroFrameworkSymbols
  }

  val metroTraceContext: IrClassSymbol? by lazy {
    builtinsFinder.findClass(ClassIds.metroTraceContext)
  }

  val metroTraceContextTrace: IrSimpleFunctionSymbol? by lazy {
    metroTraceContext?.owner?.functions?.single { it.name.asString() == "trace" }?.symbol
  }

  val metroTraceContextTraceSuspend: IrSimpleFunctionSymbol? by lazy {
    metroTraceContext
      ?.owner
      ?.functions
      ?.singleOrNull { it.name.asString() == "traceSuspend" }
      ?.symbol
  }

  val metroTraceContextInstant: IrSimpleFunctionSymbol? by lazy {
    metroTraceContext?.owner?.functions?.single { it.name.asString() == "instant" }?.symbol
  }

  val metroTraceContextChild: IrSimpleFunctionSymbol? by lazy {
    metroTraceContext?.owner?.functions?.single { it.name.asString() == "child" }?.symbol
  }

  val tracer: IrClassSymbol? by lazy {
    builtinsFinder.findClass(ClassIds.tracer)
  }

  val tracedProvider: IrClassSymbol? by lazy {
    builtinsFinder.findClass(ClassIds.tracedProvider)
  }

  val tracedSuspendProvider: IrClassSymbol? by lazy {
    builtinsFinder.findClass(ClassIds.tracedSuspendProvider)
  }

  val tracedMembersInjector: IrClassSymbol? by lazy {
    builtinsFinder.findClass(ClassIds.tracedMembersInjector)
  }

  val asContribution: IrSimpleFunctionSymbol by lazy {
    builtinsFinder
      .findFunctions(CallableId(metroRuntime.packageFqName, Names.asContribution))
      .single()
  }

  val metroCreateGraph: IrSimpleFunctionSymbol by lazy {
    builtinsFinder
      .findFunctions(CallableId(metroRuntime.packageFqName, "createGraph".asName()))
      .first()
  }

  val metroCreateGraphFactory: IrSimpleFunctionSymbol by lazy {
    builtinsFinder
      .findFunctions(CallableId(metroRuntime.packageFqName, "createGraphFactory".asName()))
      .first()
  }

  val metroCreateDynamicGraph: IrSimpleFunctionSymbol by lazy {
    builtinsFinder
      .findFunctions(CallableId(metroRuntime.packageFqName, "createDynamicGraph".asName()))
      .first()
  }

  val metroCreateDynamicGraphFactory: IrSimpleFunctionSymbol by lazy {
    builtinsFinder
      .findFunctions(CallableId(metroRuntime.packageFqName, "createDynamicGraphFactory".asName()))
      .first()
  }

  val graphLifecycleState by lazy {
    builtinsFinder.findClass(
      ClassId(FqNames.metroRuntimeInternalPackage, "GraphLifecycleState".asName()),
    )!!
  }
  val graphLifecycleCheckOpen by lazy { graphLifecycleState.requireSimpleFunction("checkOpen") }
  val graphLifecycleMarkClosed by lazy { graphLifecycleState.requireSimpleFunction("markClosed") }
  val graphLifecycleAddChild by lazy { graphLifecycleState.requireSimpleFunction("addChild") }
  val graphLifecycleAddCloseableChild by lazy {
    graphLifecycleState.requireSimpleFunction("addCloseableChild")
  }
  val graphLifecycleRemoveChild by lazy { graphLifecycleState.requireSimpleFunction("removeChild") }
  val graphLifecycleCloseChildren by lazy {
    graphLifecycleState.requireSimpleFunction("closeChildren")
  }
  val graphLifecycleRecordCloseFailure by lazy {
    graphLifecycleState.requireSimpleFunction("recordCloseFailure")
  }
  val graphLifecycleThrowCloseFailure by lazy {
    graphLifecycleState.requireSimpleFunction("throwCloseFailure")
  }

  // Only suspend graphs use these. They live in runtime-coroutines.
  val closeGraphChildren by lazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimeInternalPackage, "closeGraphChildren".asName()))
      .single()
  }
  val addSuspendCloseableChild by lazy {
    builtinsFinder
      .findFunctions(
        CallableId(FqNames.metroRuntimeInternalPackage, "addSuspendCloseableChild".asName()),
      )
      .single()
  }
  val runGraphCleanup by lazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimeInternalPackage, "runGraphCleanup".asName()))
      .single()
  }

  private val doubleCheck: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassId(metroRuntimeInternal.packageFqName, "DoubleCheck".asName()))!!
  }
  val doubleCheckCompanionObject by lazy { doubleCheck.owner.companionObject()!!.symbol }
  val doubleCheckProvider by lazy { doubleCheckCompanionObject.requireSimpleFunction("provider") }

  private val providerOfLazy: IrClassSymbol by lazy {
    builtinsFinder.findClass(
      ClassId(metroRuntimeInternal.packageFqName, "ProviderOfLazy".asName()),
    )!!
  }
  val providerOfLazyCompanionObject by lazy { providerOfLazy.owner.companionObject()!!.symbol }
  val providerOfLazyCreate: IrFunctionSymbol by lazy {
    providerOfLazyCompanionObject.requireSimpleFunction(StringNames.CREATE)
  }

  private val instanceFactory: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassIds.metroInstanceFactory)!!
  }
  val instanceFactoryCompanionObject by lazy { instanceFactory.owner.companionObject()!!.symbol }
  val instanceFactoryInvoke: IrFunctionSymbol by lazy {
    instanceFactoryCompanionObject.requireSimpleFunction(StringNames.INVOKE)
  }

  val multibindingElement: IrConstructorSymbol by lazy {
    builtinsFinder.findClass(ClassIds.MultibindingElement)!!.constructors.first()
  }

  val metroDependencyGraphAnnotationConstructor: IrConstructorSymbol by lazy {
    builtinsFinder.findClass(classIds.dependencyGraphAnnotation)!!.constructors.first()
  }

  val callableMetadataAnnotationConstructor: IrConstructorSymbol by lazy {
    builtinsFinder.findClass(ClassIds.CallableMetadata)!!.constructors.first()
  }

  val comptimeOnlyAnnotationConstructor: IrConstructorSymbol by lazy {
    builtinsFinder.findClass(ClassIds.ComptimeOnly)?.constructors?.first()!!
  }

  val hiddenFromObjCAnnotationConstructor: IrConstructorSymbol? by lazy {
    builtinsFinder.findClass(ClassIds.HiddenFromObjC)?.constructors?.first()
  }

  val metroImplMarkerConstructor: IrConstructorSymbol by lazy {
    builtinsFinder.findClass(ClassIds.metroImplMarker)!!.constructors.first()
  }

  val metroContributionConstructor: IrConstructorSymbol by lazy {
    builtinsFinder.findClass(ClassIds.metroContribution)!!.constructors.first()
  }

  val bindingContainerConstructor: IrConstructorSymbol by lazy {
    builtinsFinder
      .findClass(ClassId(metroRuntime.packageFqName, "BindingContainer".asName()))!!
      .constructors
      .first()
  }

  val contributesToConstructor: IrConstructorSymbol by lazy {
    builtinsFinder
      .findClass(ClassId(metroRuntime.packageFqName, "ContributesTo".asName()))!!
      .constructors
      .first()
  }

  val originConstructor: IrConstructorSymbol by lazy {
    builtinsFinder.findClass(ClassIds.metroOrigin)!!.constructors.first()
  }

  val jvmStaticAnnotationConstructor: IrConstructorSymbol? by lazy {
    builtinsFinder.findClass(ClassIds.JvmStatic)?.constructors?.first()
  }

  val jsStaticAnnotationConstructor: IrConstructorSymbol? by lazy {
    builtinsFinder.findClass(ClassIds.JsStatic)?.constructors?.first()
  }

  val throwsAnnotationConstructor: IrConstructorSymbol? by lazy {
    // For some reason this isn't visible until 2.3.0?
    builtinsFinder.findClass(ClassIds.Throws)?.constructors?.first()
  }

  val illegalStateExceptionClassSymbol: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassIds.IllegalStateException)!!
  }

  val metroProvider: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassId(metroRuntime.packageFqName, "Provider".asName()))!!
  }

  val metroProviderFunction: IrSimpleFunctionSymbol by lazy {
    builtinsFinder
      .findFunctions(CallableId(metroRuntime.packageFqName, "provider".asName()))
      .single()
  }

  /** `providerOf(value)`, which returns an already-boxed `InstanceFactory` as a `Provider`. */
  val metroProviderOfFunction: IrSimpleFunctionSymbol by lazy {
    builtinsFinder
      .findFunctions(CallableId(metroRuntime.packageFqName, "providerOf".asName()))
      .single()
  }

  val providerInvoke: IrSimpleFunctionSymbol by lazy {
    metroProvider.requireSimpleFunction("invoke")
  }

  val metroSuspendProvider: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassIds.metroSuspendProvider)!!
  }

  val metroSuspendLazy: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassIds.metroSuspendLazy)!!
  }

  val suspendLazyAwait: IrSimpleFunctionSymbol by lazy {
    metroSuspendLazy.requireSimpleFunction("await")
  }

  val metroSuspendProviderFunction: IrSimpleFunctionSymbol by lazy {
    builtinsFinder
      .findFunctions(CallableId(metroRuntime.packageFqName, "suspendProvider".asName()))
      .single()
  }

  val suspendProviderInvoke: IrSimpleFunctionSymbol by lazy {
    metroSuspendProvider.requireSimpleFunction("invoke")
  }

  val metroSyncSuspendProvider: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassIds.metroSyncSuspendProvider)!!
  }

  val metroSyncSuspendProviderConstructor: IrConstructorSymbol by lazy {
    metroSyncSuspendProvider.constructors.single()
  }

  private val suspendDoubleCheck: IrClassSymbol? by lazy {
    builtinsFinder.findClass(
      ClassId(metroRuntimeInternal.packageFqName, "SuspendDoubleCheck".asName()),
    )
  }
  val suspendDoubleCheckCompanionObject by lazy {
    suspendDoubleCheck?.owner?.companionObject()?.symbol
  }
  val suspendDoubleCheckProvider by lazy {
    suspendDoubleCheckCompanionObject?.requireSimpleFunction("provider")
  }

  val suspendDoubleCheckLazy by lazy {
    suspendDoubleCheckCompanionObject?.requireSimpleFunction("lazy")
  }

  private val metroDelegateFactory: IrClassSymbol by lazy {
    builtinsFinder.findClass(
      ClassId(metroRuntimeInternal.packageFqName, "DelegateFactory".asName()),
    )!!
  }

  val metroDelegateFactoryConstructor: IrConstructorSymbol by lazy {
    metroDelegateFactory.constructors.single()
  }

  val metroDelegateFactoryCompanion: IrClassSymbol by lazy {
    metroDelegateFactory.owner.companionObject()!!.symbol
  }

  val metroDelegateFactorySetDelegate: IrFunctionSymbol by lazy {
    metroDelegateFactoryCompanion.requireSimpleFunction("setDelegate")
  }

  private val metroSuspendDelegateFactory: IrClassSymbol by lazy {
    builtinsFinder.findClass(
      ClassId(metroRuntimeInternal.packageFqName, "SuspendDelegateFactory".asName()),
    )!!
  }

  val metroSuspendDelegateFactoryConstructor: IrConstructorSymbol by lazy {
    metroSuspendDelegateFactory.constructors.single()
  }

  val metroSuspendDelegateFactoryCompanion: IrClassSymbol by lazy {
    metroSuspendDelegateFactory.owner.companionObject()!!.symbol
  }

  val metroSuspendDelegateFactorySetDelegate: IrFunctionSymbol by lazy {
    metroSuspendDelegateFactoryCompanion.requireSimpleFunction("setDelegate")
  }

  val metroMembersInjector: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassId(metroRuntime.packageFqName, "MembersInjector".asName()))!!
  }

  val metroMembersInjectors: IrClassSymbol by lazy {
    builtinsFinder.findClass(
      ClassId(metroRuntimeInternal.packageFqName, "MembersInjectors".asName()),
    )!!
  }

  val metroMembersInjectorsNoOp: IrSimpleFunctionSymbol by lazy {
    metroMembersInjectors.requireSimpleFunction("noOp")
  }

  val metroFactory: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassId(metroRuntimeInternal.packageFqName, "Factory".asName()))!!
  }

  val metroSuspendFactory: IrClassSymbol by lazy {
    builtinsFinder.findClass(
      ClassId(metroRuntimeInternal.packageFqName, "SuspendFactory".asName()),
    )!!
  }

  val metroSingleIn: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassId(metroRuntime.packageFqName, "SingleIn".asName()))!!
  }

  val metroSingleInConstructor: IrConstructorSymbol by lazy { metroSingleIn.constructors.first() }

  val graphFactoryInvokeFunctionMarkerClass: IrClassSymbol by lazy {
    builtinsFinder.findClass(
      ClassId(metroRuntime.packageFqName, "GraphFactoryInvokeFunctionMarker".asName()),
    )!!
  }

  val graphFactoryInvokeFunctionMarkerConstructor: IrConstructorSymbol by lazy {
    graphFactoryInvokeFunctionMarkerClass.constructors.first()
  }

  val stdlibLazy: IrClassSymbol by lazy {
    builtinsFinder.findClass(ClassId(stdlib.packageFqName, "Lazy".asName()))!!
  }

  private val kotlinLazyValue: IrFunctionSymbol by lazy {
    stdlibLazy.getPropertyGetter("value")!!
  }

  fun providerValue(type: IrType): IrFunctionSymbol {
    val providerType = type.classOrNull ?: reportCompilerBug("No provider class found for $type")
    val classId = providerType.owner.classId
    val usesInvoke = classId == ClassIds.metroProvider || classId == ClassIds.function0
    val functionName = if (usesInvoke) StringNames.INVOKE else StringNames.GET
    return providerType.requireSimpleFunction(functionName)
  }

  fun lazyValue(type: IrType): IrFunctionSymbol {
    val lazyType = type.classOrNull ?: reportCompilerBug("No lazy class found for $type")
    return if (lazyType == stdlibLazy) {
      kotlinLazyValue
    } else {
      lazyType.requireSimpleFunction(StringNames.GET)
    }
  }

  val stdlibErrorFunction: IrFunctionSymbol by lazy {
    builtinsFinder.findFunctions(CallableId(stdlib.packageFqName, "error".asName())).first()
  }

  val stdlibCheckNotNull: IrFunctionSymbol by lazy {
    builtinsFinder.findFunctions(CallableId(stdlib.packageFqName, "checkNotNull".asName())).single {
      it.owner.parameters.size == 2
    }
  }

  /** `providerAsFunction(provider)`. Only exists in the JS runtime. */
  val providerAsFunction: IrSimpleFunctionSymbol? by lazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimeInternalPackage, "providerAsFunction".asName()))
      .firstOrNull()
  }

  /** `suspendProviderAsFunction(provider)`. Only exists in the JS runtime. */
  val suspendProviderAsFunction: IrSimpleFunctionSymbol? by lazy {
    builtinsFinder
      .findFunctions(
        CallableId(FqNames.metroRuntimeInternalPackage, "suspendProviderAsFunction".asName()),
      )
      .firstOrNull()
  }

  /** `providerMapAsFunctions(providers)`. Only exists in the JS runtime. */
  val providerMapAsFunctions: IrSimpleFunctionSymbol? by lazy {
    builtinsFinder
      .findFunctions(
        CallableId(FqNames.metroRuntimeInternalPackage, "providerMapAsFunctions".asName()),
      )
      .firstOrNull()
  }

  /** `suspendProviderMapAsFunctions(providers)`. Only exists in the JS runtime. */
  val suspendProviderMapAsFunctions: IrSimpleFunctionSymbol? by lazy {
    builtinsFinder
      .findFunctions(
        CallableId(FqNames.metroRuntimeInternalPackage, "suspendProviderMapAsFunctions".asName()),
      )
      .firstOrNull()
  }

  val emptySet by lazy {
    builtinsFinder
      .findFunctions(CallableId(stdlibCollections.packageFqName, "emptySet".asName()))
      .first()
  }

  val emptyMap by lazy {
    builtinsFinder
      .findFunctions(CallableId(stdlibCollections.packageFqName, "emptyMap".asName()))
      .first()
  }

  val setOfSingleton by lazy {
    builtinsFinder
      .findFunctions(CallableId(stdlibCollections.packageFqName, "setOf".asName()))
      .first {
        it.owner.hasShape(regularParameters = 1) && it.owner.parameters[0].varargElementType == null
      }
  }

  val buildListWithCapacity by lazy {
    builtinsFinder
      .findFunctions(CallableId(stdlibCollections.packageFqName, "buildList".asName()))
      .first { it.owner.hasShape(regularParameters = 2) }
  }

  val mutableListAdd by lazy {
    pluginContext.irBuiltIns.mutableListClass.owner.functions
      .single {
        it.name.asString() == "add" && it.hasShape(dispatchReceiver = true, regularParameters = 1)
      }
      .symbol
  }

  val iterableFold by lazy { iterableFunction("fold") }
  val iterableForEach by lazy { iterableFunction("forEach") }

  private fun iterableFunction(name: String): IrSimpleFunctionSymbol =
    builtinsFinder
      .findFunctions(CallableId(stdlibCollections.packageFqName, name.asName()))
      .single {
        it.owner.extensionReceiverParameterCompat?.type?.classOrNull ==
          pluginContext.irBuiltIns.iterableClass
      }

  val buildSetWithCapacity by lazy {
    builtinsFinder
      .findFunctions(CallableId(stdlibCollections.packageFqName, "buildSet".asName()))
      .first { it.owner.hasShape(regularParameters = 2) }
  }

  val mutableSetAdd by lazy {
    pluginContext.irBuiltIns.mutableSetClass.owner.declarations
      .filterIsInstance<IrSimpleFunction>()
      .single { it.name.asString() == "add" }
  }

  val mutableSetAddAll by lazy {
    pluginContext.irBuiltIns.mutableSetClass.owner.declarations
      .filterIsInstance<IrSimpleFunction>()
      .single { it.name.asString() == "addAll" }
  }

  val collectionSize by lazy {
    pluginContext.irBuiltIns.collectionClass.owner.declarations
      .filterIsInstance<IrProperty>()
      .single { it.name.asString() == "size" }
      .getter!!
      .symbol
  }

  val intPlus by lazy {
    pluginContext.irBuiltIns.intClass.owner.functions
      .single {
        it.name.asString() == "plus" &&
          it.hasShape(
            dispatchReceiver = true,
            regularParameters = 1,
            parameterTypes =
              listOf(pluginContext.irBuiltIns.intType, pluginContext.irBuiltIns.intType),
          )
      }
      .symbol
  }

  val intDiv by lazy {
    pluginContext.irBuiltIns.intClass.owner.functions
      .single {
        it.name.asString() == "div" &&
          it.hasShape(
            dispatchReceiver = true,
            regularParameters = 1,
            parameterTypes =
              listOf(pluginContext.irBuiltIns.intType, pluginContext.irBuiltIns.intType),
          )
      }
      .symbol
  }

  val buildMapWithCapacity by lazy {
    builtinsFinder
      .findFunctions(CallableId(stdlibCollections.packageFqName, "buildMap".asName()))
      .first { it.owner.hasShape(regularParameters = 2) }
  }

  val mutableMapPut by lazy {
    pluginContext.irBuiltIns.mutableMapClass.owner.declarations
      .filterIsInstance<IrSimpleFunction>()
      .single { it.name.asString() == "put" }
  }

  val intoMapConstructor by lazy {
    builtinsFinder
      .findClass(ClassId(metroRuntime.packageFqName, StringNames.INTO_MAP.asName()))!!
      .constructors
      .single()
  }

  val intoSetConstructor by lazy {
    builtinsFinder
      .findClass(ClassId(metroRuntime.packageFqName, StringNames.INTO_SET.asName()))!!
      .constructors
      .single()
  }

  val elementsIntoSetConstructor by lazy {
    builtinsFinder
      .findClass(ClassId(metroRuntime.packageFqName, StringNames.ELEMENTS_INTO_SET.asName()))!!
      .constructors
      .single()
  }

  val bindsConstructor by lazy {
    builtinsFinder
      .findClass(ClassId(metroRuntime.packageFqName, Names.Binds))!!
      .constructors
      .single()
  }

  val providesConstructor by lazy {
    builtinsFinder
      .findClass(ClassId(metroRuntime.packageFqName, Names.Provides))!!
      .constructors
      .single()
  }

  val graphPrivateConstructor by lazy {
    builtinsFinder.findClass(classIds.graphPrivateAnnotation)!!.constructors.single()
  }

  val assistedConstructor by lazy {
    builtinsFinder
      .findClass(ClassId(metroRuntime.packageFqName, StringNames.ASSISTED.asName()))!!
      .constructors
      .single()
  }

  val assistedMarkerConstructor by lazy {
    builtinsFinder.findClass(ClassIds.metroAssistedMarker)!!.constructors.single()
  }

  val bindsOptionalConstructor by lazy {
    builtinsFinder
      .findClass(DaggerSymbols.ClassIds.DAGGER_BINDS_OPTIONAL_OF)!!
      .constructors
      .single()
  }

  val deprecatedAnnotationConstructor: IrConstructorSymbol by lazy {
    builtinsFinder.findClass(StandardClassIds.Annotations.Deprecated)!!.constructors.first {
      it.owner.isPrimary
    }
  }

  val deprecated: IrClassSymbol by lazy {
    builtinsFinder.findClass(StandardClassIds.Annotations.Deprecated)!!
  }

  val deprecationLevel: IrClassSymbol by lazy {
    builtinsFinder.findClass(StandardClassIds.DeprecationLevel)!!
  }

  val hiddenDeprecationLevel by lazy {
    deprecationLevel.owner.declarations
      .filterIsInstance<IrEnumEntry>()
      .single { it.name.toString() == "HIDDEN" }
      .symbol
  }

  val javaOptional: IrClassSymbol by lazy { builtinsFinder.findClass(ClassIds.JavaOptional)!! }

  val javaOptionalEmpty: IrFunctionSymbol by lazy { javaOptional.requireSimpleFunction("empty") }

  val javaOptionalOf: IrFunctionSymbol by lazy { javaOptional.requireSimpleFunction("of") }

  val dependencyGraphAnnotations
    get() = classIds.dependencyGraphAnnotations

  val dependencyGraphFactoryAnnotations
    get() = classIds.dependencyGraphFactoryAnnotations

  val injectAnnotations
    get() = classIds.injectAnnotations

  val qualifierAnnotations
    get() = classIds.qualifierAnnotations

  val scopeAnnotations
    get() = classIds.scopeAnnotations

  val mapKeyAnnotations
    get() = classIds.mapKeyAnnotations

  val assistedAnnotations
    get() = classIds.assistedAnnotations

  val assistedFactoryAnnotations
    get() = classIds.assistedFactoryAnnotations

  val providerTypes
    get() = classIds.providerTypes

  val suspendProviderTypes
    get() = classIds.suspendProviderTypes

  val suspendProviderModelingTypes
    get() = classIds.suspendProviderModelingTypes

  val suspendLazyTypes
    get() = classIds.suspendLazyTypes

  val lazyTypes
    get() = classIds.lazyTypes
}

internal fun IrModuleFragment.createPackage(
  packageName: String,
  compatContext: CompatContext,
): IrPackageFragment = with(compatContext) { createEmptyExternalPackageFragmentCompat(packageName) }

internal val FqName.classId
  get() = ClassId.topLevel(this)
