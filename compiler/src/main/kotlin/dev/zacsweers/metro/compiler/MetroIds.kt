// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.JsStandardClassIds
import org.jetbrains.kotlin.name.JvmStandardClassIds
import org.jetbrains.kotlin.name.StandardClassIds

/** Names shared by the FIR and IR phases before symbols are resolved. */
internal object MetroIds {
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
    const val CONTEXT = "context"
    const val CONTRIBUTED = "contributed"
    const val CONTRIBUTION_PROVIDER_ORIGIN_CONTEXT = "contribution_provider"
    const val CREATE = "create"
    const val CREATE_FACTORY_PROVIDER = "createFactoryProvider"
    const val CREATE_GRAPH = "createGraph"
    const val CREATE_GRAPH_FACTORY = "createGraphFactory"
    const val CREATE_DYNAMIC_GRAPH = "createDynamicGraph"
    const val CREATE_DYNAMIC_GRAPH_FACTORY = "createDynamicGraphFactory"
    const val ERROR = "error"
    const val EXCLUDE = "exclude" // Anvil
    const val EXCLUDES = "excludes"
    const val FACTORY = "factory"
    const val GET = "get"
    const val GRAPH = "graph"
    const val IGNORE_QUALIFIER = "ignoreQualifier"
    const val INJECTED_FUNCTION_CLASS = "InjectedFunctionClass"
    const val INJECT_MEMBERS = "injectMembers"
    const val IMPL = "Impl"
    const val INVOKE = "invoke"
    const val MULTIBINDING = "multibinding"
    const val METRO_CONTRIBUTION_NAME_PREFIX = "MetroContribution"
    const val METRO_FACTORY = "MetroFactory"
    // Weird but here to defeat shadow jar
    val METRO_RUNTIME_PACKAGE = listOf("dev", "zacsweers", "metro").joinToString(".")
    val METRO_RUNTIME_INTERNAL_PACKAGE = "${METRO_RUNTIME_PACKAGE}.internal"
    const val DECLARATION_MIRROR = "declarationMirror"
    const val NEW_INSTANCE = "newInstance"
    const val NON_RESTARTABLE_COMPOSABLE = "NonRestartableComposable"
    const val PRIORITY = "priority"
    const val PROVIDER = "provider"
    const val CALLABLE_METADATA = "CallableMetadata"
    const val RANK = "rank"
    const val REPLACES = "replaces"
    const val SCOPE = "scope"
    const val STABLE = "Stable"
    const val SWITCHING_PROVIDER = "switchingProvider"
  }

  object FqNames {
    // Weird but here to defeat shadow jar
    val androidxTracing = FqName(listOf("androidx", "tracing").joinToString("."))
    val composeRuntime = FqName("androidx.compose.runtime")
    val kotlinPackage = StandardClassIds.BASE_KOTLIN_PACKAGE
    val kotlinJvm = FqName("kotlin.jvm")
    val javaUtil = FqName("java.util")
    val kotlinCollectionsPackageFqn = StandardClassIds.BASE_COLLECTIONS_PACKAGE
    val metroHintsPackage = MetroHints.packageFqName
    val metroRuntimeInternalPackage = FqName(StringNames.METRO_RUNTIME_INTERNAL_PACKAGE)
    val metroRuntimePackage = FqName(StringNames.METRO_RUNTIME_PACKAGE)
    val metroTraceInternalPackage = FqName("dev.zacsweers.metro.trace.internal")
    val daggerRuntimeInternal = FqName("dagger.internal")
    val guiceRuntimePackage = FqName("com.google.inject")
    private val interop = metroRuntimePackage.child("interop".asName())
    val javaxInterop = interop.child("javax".asName())
    val jakartaInterop = interop.child("jakarta".asName())
    val guiceInterop = interop.child("guice".asName())
    val daggerInterop = interop.child("dagger".asName())
    val daggerInteropInternal = daggerInterop.child("internal".asName())
    val GraphFactoryInvokeFunctionMarkerClass =
      metroRuntimeInternalPackage.child("GraphFactoryInvokeFunctionMarker".asName())
    val CallableMetadataClass =
      metroRuntimeInternalPackage.child(StringNames.CALLABLE_METADATA.asName())
    val MetroContribution = MetroClassIds.metroContribution.asSingleFqName()

    fun scopeHint(scopeClassId: ClassId): FqName {
      return MetroHints.hintCallableId(scopeClassId).asSingleFqName()
    }
  }

  object ClassIds {
    val Composable = MetroClassIds.composable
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
    val metroSwitchingProvider =
      ClassId(FqNames.metroRuntimeInternalPackage, "SwitchingProvider".asName())
    val metroSingleCheckSwitchingProvider =
      ClassId(FqNames.metroRuntimeInternalPackage, "SingleCheckSwitchingProvider".asName())
    val metroSuspendSwitchingProvider =
      ClassId(FqNames.metroRuntimeInternalPackage, "SuspendSwitchingProvider".asName())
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

    val commonMetroProviders =
      setOf(metroProvider, metroFactory, metroSuspendFactory, metroInstanceFactory)

    val javaxProvider = ClassId(FqName("javax.inject"), Names.ProviderClass)
    val jakartaProvider = ClassId(FqName("jakarta.inject"), Names.ProviderClass)
    val guiceAssisted =
      ClassId(FqNames.guiceRuntimePackage.child("assistedinject".asName()), Names.Assisted)
    val guiceProvider = ClassId(FqNames.guiceRuntimePackage, Names.ProviderClass)
    val guiceModule = ClassId(FqNames.guiceRuntimePackage, "Module".asName())

    private val daggerRuntimePackageFqName = FqName("dagger")
    private val daggerMultibindsPackageFqName = FqName("dagger.multibindings")
    private val daggerAssistedPackageFqName = FqName("dagger.assisted")
    val daggerLazy = ClassId(daggerRuntimePackageFqName, "Lazy".asName())
    val daggerModule = ClassId(daggerRuntimePackageFqName, "Module".asName())
    val daggerReusable = ClassId(daggerRuntimePackageFqName, "Reusable".asName())
    val daggerBindsOptionalOf = MetroClassIds.daggerBindsOptionalOf
    val daggerMembersInjector = ClassId(daggerRuntimePackageFqName, "MembersInjector".asName())
    val daggerInternalProvider = ClassId(FqNames.daggerRuntimeInternal, Names.ProviderClass)
    val daggerInternalSetFactory = ClassId(FqNames.daggerRuntimeInternal, "SetFactory".asName())
    val daggerInternalMapProviderFactory =
      ClassId(FqNames.daggerRuntimeInternal, "MapProviderFactory".asName())
    val daggerInternalMapFactory = ClassId(FqNames.daggerRuntimeInternal, "MapFactory".asName())
    val daggerMultibinds = ClassId(daggerMultibindsPackageFqName, "Multibinds".asName())
    val daggerAssistedInject = ClassId(daggerAssistedPackageFqName, "AssistedInject".asName())
    val daggerInjectedFieldSignature =
      ClassId(FqNames.daggerRuntimeInternal, "InjectedFieldSignature".asName())

    val daggerPrimitives =
      setOf(
        daggerInternalProvider,
        daggerLazy,
        daggerInternalSetFactory,
        daggerInternalMapProviderFactory,
        daggerInternalMapFactory,
      )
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
    val rank = StringNames.RANK.asName()
    val receiver = "receiver".asName()
    val replaces = StringNames.REPLACES.asName()
    val subcomponents = "subcomponents".asName()
    val scope = StringNames.SCOPE.asName()
    val unwrapValue = "unwrapValue".asName()
    val implicitClassKey = "implicitClassKey".asName()
  }
}
