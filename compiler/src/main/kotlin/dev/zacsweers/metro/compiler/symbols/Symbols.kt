// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.symbols

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.MetroIds.ClassIds
import dev.zacsweers.metro.compiler.MetroIds.FqNames
import dev.zacsweers.metro.compiler.MetroIds.Names
import dev.zacsweers.metro.compiler.MetroIds.StringNames
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.extensionReceiverParameterCompat
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.requireSimpleFunction
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.declarations.IrEnumEntry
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
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.StandardClassIds

@SingleIn(IrScope::class)
@Inject
internal class Symbols(
  val pluginContext: IrPluginContext,
  private val builtinsFinder: CompatContext.DeclarationFinderCompat,
  val classIds: dev.zacsweers.metro.compiler.ClassIds,
  val options: MetroOptions,
  extensions: MetroExtensionRegistrar,
) {
  /** Getter for the `kotlin.jvm.java` extension property on `KClass<T>` -> `Class<T>`. */
  val kClassJavaPropertyGetter: IrSimpleFunctionSymbol? by irLazy {
    builtinsFinder
      .findProperties(CallableId(FqNames.kotlinJvm, "java".asName()))
      .firstOrNull()
      ?.owner
      ?.getter
      ?.symbol
  }

  val mapEntryClassSymbol: IrClassSymbol by irLazy {
    builtinsFinder.findClass(StandardClassIds.MapEntry)!!
  }

  /** `kotlin.collections.mapKeys` extension function for Map. */
  val mapKeysFunction: IrSimpleFunctionSymbol by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.kotlinCollectionsPackageFqn, "mapKeys".asName()))
      .first()
  }

  /** Getter for the `key` property on `Map.Entry`. */
  val mapEntryKeyGetter: IrSimpleFunctionSymbol by irLazy {
    val mapEntryClassId = StandardClassIds.Map.createNestedClassId("Entry".asName())
    builtinsFinder
      .findProperties(CallableId(mapEntryClassId, "key".asName()))
      .first()
      .owner
      .getter!!
      .symbol
  }

  val metroFrameworkSymbols = MetroFrameworkSymbols(builtinsFinder)

  private val daggerSymbols =
    if (options.enableDaggerRuntimeInterop) {
      DaggerSymbols(builtinsFinder, metroFrameworkSymbols)
    } else {
      null
    }

  fun requireDaggerSymbols(): DaggerSymbols =
    daggerSymbols ?: reportCompilerBug("Dagger symbols are not available!")

  private val guiceSymbols =
    if (options.enableGuiceRuntimeInterop) {
      GuiceSymbols(builtinsFinder, metroFrameworkSymbols)
    } else {
      null
    }

  val providerTypeConverter =
    ProviderTypeConverter(
      MetroProviderFramework(metroFrameworkSymbols, options.enableFunctionProviders),
      buildMap {
        if (daggerSymbols == null && guiceSymbols == null) {
          return@buildMap
        }

        // Guice 7 and Dagger share the Jakarta provider adapter.
        val jakarta =
          InteropProviderFramework(
            builtinsFinder,
            FqNames.jakartaInterop,
            StringNames.AS_JAKARTA_PROVIDER,
          )
        put(ClassIds.jakartaProvider, jakarta)

        if (daggerSymbols != null) {
          put(
            ClassIds.javaxProvider,
            InteropProviderFramework(
              builtinsFinder,
              FqNames.javaxInterop,
              StringNames.AS_JAVAX_PROVIDER,
            ),
          )
          val dagger = DaggerProviderFramework(daggerSymbols, jakarta)

          for (type in ClassIds.daggerPrimitives) {
            put(type, dagger)
          }
        }

        if (guiceSymbols != null) {
          put(
            ClassIds.guiceProvider,
            InteropProviderFramework(
              builtinsFinder,
              FqNames.guiceInterop,
              StringNames.AS_GUICE_PROVIDER,
            ),
          )
        }
      },
    )

  fun providerSymbolsFor(type: IrType?): FrameworkSymbols {
    val classId = type?.classOrNull?.owner?.classId ?: return metroFrameworkSymbols

    // Dagger owns Jakarta multibindings when both integrations are enabled.
    if (daggerSymbols != null && classId in daggerSymbols.primitives) {
      return daggerSymbols
    }

    if (guiceSymbols != null && classId in guiceSymbols.primitives) {
      return guiceSymbols
    }

    return metroFrameworkSymbols
  }

  val metroTraceContext: IrClassSymbol? by irLazy {
    builtinsFinder.findClass(ClassIds.metroTraceContext)
  }

  val metroTraceContextTrace: IrSimpleFunctionSymbol? by irLazy {
    metroTraceContext?.owner?.functions?.single { it.name.asString() == "trace" }?.symbol
  }

  val metroTraceContextTraceSuspend: IrSimpleFunctionSymbol? by irLazy {
    metroTraceContext
      ?.owner
      ?.functions
      ?.singleOrNull { it.name.asString() == "traceSuspend" }
      ?.symbol
  }

  val metroTraceContextInstant: IrSimpleFunctionSymbol? by irLazy {
    metroTraceContext?.owner?.functions?.single { it.name.asString() == "instant" }?.symbol
  }

  val metroTraceContextChild: IrSimpleFunctionSymbol? by irLazy {
    metroTraceContext?.owner?.functions?.single { it.name.asString() == "child" }?.symbol
  }

  val tracer: IrClassSymbol? by irLazy {
    builtinsFinder.findClass(ClassIds.tracer)
  }

  val tracedProvider: IrClassSymbol? by irLazy {
    builtinsFinder.findClass(ClassIds.tracedProvider)
  }

  val tracedSuspendProvider: IrClassSymbol? by irLazy {
    builtinsFinder.findClass(ClassIds.tracedSuspendProvider)
  }

  val tracedMembersInjector: IrClassSymbol? by irLazy {
    builtinsFinder.findClass(ClassIds.tracedMembersInjector)
  }

  val asContribution: IrSimpleFunctionSymbol by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimePackage, Names.asContribution))
      .single()
  }

  val metroCreateGraph: IrSimpleFunctionSymbol by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimePackage, "createGraph".asName()))
      .first()
  }

  val metroCreateGraphFactory: IrSimpleFunctionSymbol by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimePackage, "createGraphFactory".asName()))
      .first()
  }

  val metroCreateDynamicGraph: IrSimpleFunctionSymbol by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimePackage, "createDynamicGraph".asName()))
      .first()
  }

  val metroCreateDynamicGraphFactory: IrSimpleFunctionSymbol by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimePackage, "createDynamicGraphFactory".asName()))
      .first()
  }

  val graphLifecycleState by irLazy {
    builtinsFinder.findClass(
      ClassId(FqNames.metroRuntimeInternalPackage, "GraphLifecycleState".asName()),
    )!!
  }
  val graphLifecycleCheckOpen by irLazy { graphLifecycleState.requireSimpleFunction("checkOpen") }
  val graphLifecycleMarkClosed by irLazy { graphLifecycleState.requireSimpleFunction("markClosed") }
  val graphLifecycleAddChild by irLazy { graphLifecycleState.requireSimpleFunction("addChild") }
  val graphLifecycleAddCloseableChild by irLazy {
    graphLifecycleState.requireSimpleFunction("addCloseableChild")
  }
  val graphLifecycleRemoveChild by irLazy {
    graphLifecycleState.requireSimpleFunction("removeChild")
  }
  val graphLifecycleCloseChildren by irLazy {
    graphLifecycleState.requireSimpleFunction("closeChildren")
  }
  val graphLifecycleRecordCloseFailure by irLazy {
    graphLifecycleState.requireSimpleFunction("recordCloseFailure")
  }
  val graphLifecycleThrowCloseFailure by irLazy {
    graphLifecycleState.requireSimpleFunction("throwCloseFailure")
  }

  // Only suspend graphs use these. They live in runtime-coroutines.
  val closeGraphChildren by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimeInternalPackage, "closeGraphChildren".asName()))
      .single()
  }
  val addSuspendCloseableChild by irLazy {
    builtinsFinder
      .findFunctions(
        CallableId(FqNames.metroRuntimeInternalPackage, "addSuspendCloseableChild".asName()),
      )
      .single()
  }
  val runGraphCleanup by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimeInternalPackage, "runGraphCleanup".asName()))
      .single()
  }

  val multibindingElement: IrConstructorSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.MultibindingElement)!!.constructors.first()
  }

  val metroDependencyGraphAnnotationConstructor: IrConstructorSymbol by irLazy {
    builtinsFinder.findClass(classIds.dependencyGraphAnnotation)!!.constructors.first()
  }

  val callableMetadataAnnotationConstructor: IrConstructorSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.CallableMetadata)!!.constructors.first()
  }

  val comptimeOnlyAnnotationConstructor: IrConstructorSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.ComptimeOnly)?.constructors?.first()!!
  }

  val hiddenFromObjCAnnotationConstructor: IrConstructorSymbol? by irLazy {
    builtinsFinder.findClass(ClassIds.HiddenFromObjC)?.constructors?.first()
  }

  val metroImplMarkerConstructor: IrConstructorSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroImplMarker)!!.constructors.first()
  }

  val metroContributionConstructor: IrConstructorSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroContribution)!!.constructors.first()
  }

  val bindingContainerConstructor: IrConstructorSymbol by irLazy {
    builtinsFinder.findClass(MetroClassIds.bindingContainer)!!.constructors.first()
  }

  val contributesToConstructor: IrConstructorSymbol by irLazy {
    builtinsFinder.findClass(MetroClassIds.contributesTo)!!.constructors.first()
  }

  val originConstructor: IrConstructorSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroOrigin)!!.constructors.first()
  }

  val jvmStaticAnnotationConstructor: IrConstructorSymbol? by irLazy {
    builtinsFinder.findClass(ClassIds.JvmStatic)?.constructors?.first()
  }

  val jsStaticAnnotationConstructor: IrConstructorSymbol? by irLazy {
    builtinsFinder.findClass(ClassIds.JsStatic)?.constructors?.first()
  }

  val metroProvider: IrClassSymbol
    get() = metroFrameworkSymbols.canonicalProviderType

  val metroProviderFunction: IrSimpleFunctionSymbol by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimePackage, "provider".asName()))
      .single()
  }

  /** `providerOf(value)`, which returns an already-boxed `InstanceFactory` as a `Provider`. */
  val metroProviderOfFunction: IrSimpleFunctionSymbol by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimePackage, "providerOf".asName()))
      .single()
  }

  val providerInvoke: IrSimpleFunctionSymbol by irLazy {
    metroProvider.requireSimpleFunction("invoke")
  }

  val metroSuspendProvider: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroSuspendProvider)!!
  }

  val metroSuspendLazy: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroSuspendLazy)!!
  }

  val suspendLazyAwait: IrSimpleFunctionSymbol by irLazy {
    metroSuspendLazy.requireSimpleFunction("await")
  }

  val metroSuspendProviderFunction: IrSimpleFunctionSymbol by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimePackage, "suspendProvider".asName()))
      .single()
  }

  val suspendProviderInvoke: IrSimpleFunctionSymbol by irLazy {
    metroSuspendProvider.requireSimpleFunction("invoke")
  }

  val metroSwitchingProvider: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroSwitchingProvider)!!
  }

  val metroSuspendSwitchingProvider: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroSuspendSwitchingProvider)!!
  }

  val switchingProviderInvoke: IrSimpleFunctionSymbol by irLazy {
    metroSwitchingProvider.requireSimpleFunction(StringNames.INVOKE)
  }

  val suspendSwitchingProviderInvoke: IrSimpleFunctionSymbol by irLazy {
    metroSuspendSwitchingProvider.requireSimpleFunction(StringNames.INVOKE)
  }

  val indexedBindingCache: IrClassSymbol by irLazy {
    builtinsFinder.findClass(MetroClassIds.indexedBindingCache)!!
  }

  val suspendIndexedBindingCache: IrClassSymbol by irLazy {
    builtinsFinder.findClass(MetroClassIds.suspendIndexedBindingCache)!!
  }

  val indexedBindingCacheGet by irLazy {
    indexedBindingCache.requireSimpleFunction(StringNames.GET)
  }

  val suspendIndexedBindingCacheGet by irLazy {
    suspendIndexedBindingCache.requireSimpleFunction(StringNames.GET)
  }

  val indexedBindingCacheProvider by irLazy {
    indexedBindingCache.requireSimpleFunction(StringNames.PROVIDER)
  }

  val suspendIndexedBindingCacheProvider by irLazy {
    suspendIndexedBindingCache.requireSimpleFunction(StringNames.PROVIDER)
  }

  val metroSyncSuspendProvider: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroSyncSuspendProvider)!!
  }

  val metroSyncSuspendProviderConstructor: IrConstructorSymbol by irLazy {
    metroSyncSuspendProvider.constructors.single()
  }

  private val suspendDoubleCheck: IrClassSymbol? by irLazy {
    builtinsFinder.findClass(
      MetroClassIds.suspendDoubleCheck,
    )
  }
  val suspendDoubleCheckCompanionObject by irLazy {
    suspendDoubleCheck?.owner?.companionObject()?.symbol
  }
  val suspendDoubleCheckProvider by irLazy {
    suspendDoubleCheckCompanionObject?.requireSimpleFunction("provider")
  }
  val suspendDoubleCheckSwitchingProvider by irLazy {
    suspendDoubleCheckCompanionObject?.requireSimpleFunction(StringNames.SWITCHING_PROVIDER)
  }

  val suspendDoubleCheckLazy by irLazy {
    suspendDoubleCheckCompanionObject?.requireSimpleFunction("lazy")
  }

  private val metroDelegateFactory: IrClassSymbol by irLazy {
    builtinsFinder.findClass(
      ClassId(FqNames.metroRuntimeInternalPackage, "DelegateFactory".asName()),
    )!!
  }

  val metroDelegateFactoryConstructor: IrConstructorSymbol by irLazy {
    metroDelegateFactory.constructors.single()
  }

  val metroDelegateFactoryCompanion: IrClassSymbol by irLazy {
    metroDelegateFactory.owner.companionObject()!!.symbol
  }

  val metroDelegateFactorySetDelegate: IrFunctionSymbol by irLazy {
    metroDelegateFactoryCompanion.requireSimpleFunction("setDelegate")
  }

  private val metroSuspendDelegateFactory: IrClassSymbol by irLazy {
    builtinsFinder.findClass(
      ClassId(FqNames.metroRuntimeInternalPackage, "SuspendDelegateFactory".asName()),
    )!!
  }

  val metroSuspendDelegateFactoryConstructor: IrConstructorSymbol by irLazy {
    metroSuspendDelegateFactory.constructors.single()
  }

  val metroSuspendDelegateFactoryCompanion: IrClassSymbol by irLazy {
    metroSuspendDelegateFactory.owner.companionObject()!!.symbol
  }

  val metroSuspendDelegateFactorySetDelegate: IrFunctionSymbol by irLazy {
    metroSuspendDelegateFactoryCompanion.requireSimpleFunction("setDelegate")
  }

  val metroMembersInjector: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.MembersInjector)!!
  }

  val metroMembersInjectors: IrClassSymbol by irLazy {
    builtinsFinder.findClass(
      ClassId(FqNames.metroRuntimeInternalPackage, "MembersInjectors".asName()),
    )!!
  }

  val metroMembersInjectorsNoOp: IrSimpleFunctionSymbol by irLazy {
    metroMembersInjectors.requireSimpleFunction("noOp")
  }

  val metroFactory: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroFactory)!!
  }

  val metroSuspendFactory: IrClassSymbol by irLazy {
    builtinsFinder.findClass(
      ClassIds.metroSuspendFactory,
    )!!
  }

  val metroSingleIn: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroSingleIn)!!
  }

  val metroSingleInConstructor: IrConstructorSymbol by irLazy { metroSingleIn.constructors.first() }

  val stdlibLazy: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.Lazy)!!
  }

  private val kotlinLazyValue: IrFunctionSymbol by irLazy {
    stdlibLazy.getPropertyGetter("value")!!
  }

  fun providerValue(type: IrType): IrFunctionSymbol {
    val providerType = type.classOrNull ?: reportCompilerBug("No provider class found for $type")
    val classId = providerType.owner.classId
    val usesInvoke = classId == ClassIds.metroProvider || classId == ClassIds.function0
    val functionName =
      if (usesInvoke) {
        StringNames.INVOKE
      } else {
        StringNames.GET
      }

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

  /** Older runtimes and builds without inlining keep the original provider field. */
  val scopedConstructor: IrSimpleFunctionSymbol? by irLazy {
    if (extensions.disableInline) {
      return@irLazy null
    }

    val id = CallableId(FqNames.metroRuntimeInternalPackage, "scopedConstructor".asName())
    builtinsFinder.findFunctions(id).singleOrNull {
      val fn = it.owner
      val matches = fn.typeParameters.size == 2 && fn.hasShape(regularParameters = 4)
      val canInline = fn.isInline && fn.parameters.none { parameter -> parameter.isNoinline }
      matches && canInline
    }
  }

  val jvmVolatile: IrConstructorSymbol? by irLazy {
    val id = ClassId(FqNames.kotlinJvm, "Volatile".asName())
    builtinsFinder.findClass(id)?.constructors?.singleOrNull()
  }

  val stdlibErrorFunction: IrFunctionSymbol by irLazy {
    builtinsFinder.findFunctions(CallableId(FqNames.kotlinPackage, "error".asName())).first()
  }

  /** `providerAsFunction(provider)`. Only exists in the JS runtime. */
  val providerAsFunction: IrSimpleFunctionSymbol? by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.metroRuntimeInternalPackage, "providerAsFunction".asName()))
      .firstOrNull()
  }

  /** `suspendProviderAsFunction(provider)`. Only exists in the JS runtime. */
  val suspendProviderAsFunction: IrSimpleFunctionSymbol? by irLazy {
    builtinsFinder
      .findFunctions(
        CallableId(FqNames.metroRuntimeInternalPackage, "suspendProviderAsFunction".asName()),
      )
      .firstOrNull()
  }

  /** `providerMapAsFunctions(providers)`. Only exists in the JS runtime. */
  val providerMapAsFunctions: IrSimpleFunctionSymbol? by irLazy {
    builtinsFinder
      .findFunctions(
        CallableId(FqNames.metroRuntimeInternalPackage, "providerMapAsFunctions".asName()),
      )
      .firstOrNull()
  }

  /** `suspendProviderMapAsFunctions(providers)`. Only exists in the JS runtime. */
  val suspendProviderMapAsFunctions: IrSimpleFunctionSymbol? by irLazy {
    builtinsFinder
      .findFunctions(
        CallableId(FqNames.metroRuntimeInternalPackage, "suspendProviderMapAsFunctions".asName()),
      )
      .firstOrNull()
  }

  val emptySet by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.kotlinCollectionsPackageFqn, "emptySet".asName()))
      .first()
  }

  val emptyMap by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.kotlinCollectionsPackageFqn, "emptyMap".asName()))
      .first()
  }

  val setOfSingleton by irLazy {
    builtinsFinder
      .findFunctions(CallableId(FqNames.kotlinCollectionsPackageFqn, "setOf".asName()))
      .first {
        it.owner.hasShape(regularParameters = 1) && it.owner.parameters[0].varargElementType == null
      }
  }

  val buildListWithCapacity by irLazy { collectionBuilder("buildList") }
  val buildSetWithCapacity by irLazy { collectionBuilder("buildSet") }
  val buildMapWithCapacity by irLazy { collectionBuilder("buildMap") }

  private fun collectionBuilder(name: String): IrSimpleFunctionSymbol =
    builtinsFinder
      .findFunctions(CallableId(FqNames.kotlinCollectionsPackageFqn, name.asName()))
      .first {
        it.owner.hasShape(regularParameters = 2)
      }

  val mutableListAdd by irLazy {
    pluginContext.irBuiltIns.mutableListClass.owner.functions
      .single {
        it.name.asString() == "add" && it.hasShape(dispatchReceiver = true, regularParameters = 1)
      }
      .symbol
  }

  val iterableFold by irLazy { iterableFunction("fold") }
  val iterableForEach by irLazy { iterableFunction("forEach") }

  private fun iterableFunction(name: String): IrSimpleFunctionSymbol =
    builtinsFinder
      .findFunctions(CallableId(FqNames.kotlinCollectionsPackageFqn, name.asName()))
      .single {
        it.owner.extensionReceiverParameterCompat?.type?.classOrNull ==
          pluginContext.irBuiltIns.iterableClass
      }

  val mutableSetAdd by irLazy {
    pluginContext.irBuiltIns.mutableSetClass.owner.declarations
      .filterIsInstance<IrSimpleFunction>()
      .single { it.name.asString() == "add" }
  }

  val mutableSetAddAll by irLazy {
    pluginContext.irBuiltIns.mutableSetClass.owner.declarations
      .filterIsInstance<IrSimpleFunction>()
      .single { it.name.asString() == "addAll" }
  }

  val collectionSize by irLazy {
    pluginContext.irBuiltIns.collectionClass.owner.declarations
      .filterIsInstance<IrProperty>()
      .single { it.name.asString() == "size" }
      .getter!!
      .symbol
  }

  val intPlus by irLazy {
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

  val intDiv by irLazy {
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

  val mutableMapPut by irLazy {
    pluginContext.irBuiltIns.mutableMapClass.owner.declarations
      .filterIsInstance<IrSimpleFunction>()
      .single { it.name.asString() == "put" }
  }

  val intoMapConstructor by irLazy {
    builtinsFinder.findClass(ClassIds.metroIntoMap)!!.constructors.single()
  }

  val intoSetConstructor by irLazy {
    builtinsFinder.findClass(ClassIds.metroIntoSet)!!.constructors.single()
  }

  val elementsIntoSetConstructor by irLazy {
    builtinsFinder.findClass(MetroClassIds.elementsIntoSet)!!.constructors.single()
  }

  val bindsConstructor by irLazy {
    builtinsFinder.findClass(ClassIds.metroBinds)!!.constructors.single()
  }

  val providesConstructor by irLazy {
    builtinsFinder.findClass(ClassIds.metroProvides)!!.constructors.single()
  }

  val graphPrivateConstructor by irLazy {
    builtinsFinder.findClass(classIds.graphPrivateAnnotation)!!.constructors.single()
  }

  val assistedMarkerConstructor by irLazy {
    builtinsFinder.findClass(ClassIds.metroAssistedMarker)!!.constructors.single()
  }

  val bindsOptionalConstructor by irLazy {
    builtinsFinder.findClass(ClassIds.daggerBindsOptionalOf)!!.constructors.single()
  }

  val deprecatedAnnotationConstructor: IrConstructorSymbol by irLazy {
    builtinsFinder.findClass(StandardClassIds.Annotations.Deprecated)!!.constructors.first {
      it.owner.isPrimary
    }
  }

  val deprecated: IrClassSymbol by irLazy {
    builtinsFinder.findClass(StandardClassIds.Annotations.Deprecated)!!
  }

  val deprecationLevel: IrClassSymbol by irLazy {
    builtinsFinder.findClass(StandardClassIds.DeprecationLevel)!!
  }

  val hiddenDeprecationLevel by irLazy {
    deprecationLevel.owner.declarations
      .filterIsInstance<IrEnumEntry>()
      .single { it.name.toString() == "HIDDEN" }
      .symbol
  }

  val javaOptional: IrClassSymbol by irLazy { builtinsFinder.findClass(ClassIds.JavaOptional)!! }

  val javaOptionalEmpty: IrFunctionSymbol by irLazy { javaOptional.requireSimpleFunction("empty") }

  val javaOptionalOf: IrFunctionSymbol by irLazy { javaOptional.requireSimpleFunction("of") }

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
