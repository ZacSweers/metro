// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.DECLARATION_RETURN_TYPE
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.INLINE_FUN_MODIFIER
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.MODALITY_MODIFIER
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.NAME_IDENTIFIER
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.OVERRIDE_MODIFIER
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.PARAMETER_VARARG_MODIFIER
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.TYPE_PARAMETERS_LIST
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.VAL_OR_VAR_NODE
import dev.zacsweers.metro.compiler.compat.DiagnosticPosition.VISIBILITY_MODIFIER
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.ADHOC_GRAPH_EXTENSION_FACTORY
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.AGGREGATION_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.AMBIGUOUS_DERIVED_BINDING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.AMBIGUOUS_INJECT_CONSTRUCTOR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.ASSISTED_FACTORIES_CANNOT_BE_LAZY
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.ASSISTED_FACTORY_SUSPEND_REQUIRED
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.ASSISTED_INJECTION_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.ASSISTED_INJECTION_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.AS_CONTRIBUTION_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.BINDING_CONTAINER_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.BINDING_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.BINDS_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.BINDS_OPTIONAL_OF_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.BINDS_OPTIONAL_OF_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.CANNOT_HAVE_INJECT_IN_MULTIPLE_TARGETS
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.CANNOT_HAVE_MULTIPLE_INJECTED_CONSTRUCTORS
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.CLOSE_ONLY_BINDING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.CONFLICTING_ANNOTATION_ROLES
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.CONFLICTING_PROVIDES_SCOPE
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.CONTRIBUTES_TO_COULD_BE_BINDING_CONTAINER
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.CREATE_DYNAMIC_GRAPH_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.CREATE_GRAPH_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DAGGER_LAZY_CLASS_KEY_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DAGGER_MODULE_SUBCOMPONENTS_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DAGGER_REUSABLE_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DEFAULT_BINDING_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DEPENDENCY_GRAPH_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DEPENDENCY_GRAPH_MUTABLE_PROPERTY
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DERIVED_BINDINGS_NOT_ENABLED
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DERIVED_BINDING_OVERLAP_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DERIVED_BINDING_OVERLAP_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DESUGARED_PROVIDER_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DESUGARED_PROVIDER_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DIVERGENT_DERIVED_BINDING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DUPLICATE_BINDING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.DUPLICATE_MAP_KEY
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.EMPTY_MULTIBINDING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.EXPOSE_IMPL_TYPE_WITHOUT_CONTRIBUTION_PROVIDERS
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.FACTORY_MUST_HAVE_ONE_ABSTRACT_FUNCTION
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.FUNCTION_INJECT_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.FUNCTION_INJECT_TYPE_PARAMETERS_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.GRAPH_CREATORS_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.GRAPH_CREATORS_VARARG_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.GRAPH_DEPENDENCY_CYCLE
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.INCOMPATIBLE_OVERRIDES
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.INCOMPATIBLE_RETURN_TYPES
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.INCOMPATIBLE_SCOPE
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.INJECTED_CLASSES_MUST_BE_VISIBLE
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.INLINABLE_PROVIDES_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.INLINE_PROVIDES_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.INTEROP_ANNOTATION_ARGS_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.INTEROP_ANNOTATION_ARGS_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.INTRINSIC_BINDING_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.INVALID_ASSISTED_BINDING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.KNOWN_KOTLINC_BUG_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.KNOWN_KOTLINC_BUG_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.LOCAL_CLASSES_CANNOT_BE_INJECTED
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MAP_KEY_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MAP_KEY_IMPLICIT_CLASS_KEY_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MAP_KEY_REDUNDANT_IMPLICIT_CLASS_KEY
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MAP_KEY_TYPE_PARAM_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MAP_KEY_WITHOUT_CONTRIBUTES_INTO_MAP
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MAP_KEY_WITHOUT_INTO_MAP
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MEMBERS_INJECT_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MEMBERS_INJECT_RETURN_TYPE_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MEMBERS_INJECT_STATUS_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MEMBERS_INJECT_TYPE_PARAMETERS_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MEMBERS_INJECT_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MEMBER_INJECTION_OVER_SUSPEND_BINDING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.METRO_DECLARATION_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.METRO_DECLARATION_VISIBILITY_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.METRO_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.METRO_TRACE_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.METRO_TYPE_PARAMETERS_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.METRO_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MISSING_BINDING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MISSING_RUNTIME_COROUTINES
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MULTIBINDING_CONFLICT
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MULTIBINDING_OVER_SUSPEND_BINDINGS
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MULTIBINDS_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.MULTIBINDS_OVERRIDE_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.NON_EXPOSED_IMPL_TYPE
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.NON_PUBLIC_CONTRIBUTION_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.NON_PUBLIC_CONTRIBUTION_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.ONLY_CLASSES_CAN_BE_INJECTED
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.ONLY_FINAL_AND_OPEN_CLASSES_CAN_BE_INJECTED
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.OPTIONAL_BINDING_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.OPTIONAL_BINDING_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.PRIVATE_BINDING_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.PRIVATE_CONTRIBUTION_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.PROVIDERS_OF_LAZY_MUST_BE_METRO_ONLY
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.PROVIDER_OVERRIDES
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.PROVIDES_COULD_BE_BINDS
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.PROVIDES_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.PROVIDES_PROPERTIES_CANNOT_BE_PRIVATE
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.PROVIDES_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.QUALIFIER_OVERRIDE_MISMATCH
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.REDUNDANT_PROVIDES
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.REIFIED_PROVIDES_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SCOPED_GRAPH_ACCESSOR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SCOPED_GRAPH_FACTORY_PARAMETER
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SCOPED_PROVIDES_SHOULD_BE_PRIVATE_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SCOPED_PROVIDES_SHOULD_BE_PRIVATE_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SOURCELESS_METRO_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SOURCELESS_METRO_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SUGGEST_CLASS_INJECTION
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SUSPEND_BINDING_FROM_NON_SUSPEND_ACCESSOR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SUSPEND_BINDING_WRAPPED_IN_LAZY
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SUSPEND_BINDING_WRAPPED_IN_PROVIDER
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SUSPEND_PROVIDERS_NOT_ENABLED
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SUSPICIOUS_AGGREGATION_SCOPE
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SUSPICIOUS_MEMBER_INJECT_FUNCTION
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SUSPICIOUS_OBJECT_INJECTION_WARNING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SUSPICIOUS_SET_INTO_SET
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.SUSPICIOUS_UNUSED_MULTIBINDING
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.UNPROCESSED_UPSTREAM_DECLARATION
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.UNSCOPED_LIFECYCLE_PARAMETER
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.UNSUPPORTED_SUSPEND_MAP_VALUE
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.UNUSED_GRAPH_INPUT_ERROR
import dev.zacsweers.metro.compiler.fir.MetroDiagnostics.UNUSED_GRAPH_INPUT_WARNING
import dev.zacsweers.metro.compiler.fir.error0Compat as error0
import dev.zacsweers.metro.compiler.fir.error1Compat as error1
import dev.zacsweers.metro.compiler.fir.error2Compat as error2
import dev.zacsweers.metro.compiler.fir.warning0Compat as warning0
import dev.zacsweers.metro.compiler.fir.warning1Compat as warning1
import org.jetbrains.kotlin.diagnostics.AbstractKtDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactoryToRendererMap
import org.jetbrains.kotlin.diagnostics.KtDiagnosticRenderers.TO_STRING
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.KtSourcelessDiagnosticFactory
import org.jetbrains.kotlin.diagnostics.errorWithoutSource
import org.jetbrains.kotlin.diagnostics.rendering.BaseDiagnosticRendererFactory
import org.jetbrains.kotlin.diagnostics.rendering.CommonRenderers.STRING
import org.jetbrains.kotlin.diagnostics.warningWithoutSource
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtElement

internal class MetroDiagnostics(compat: CompatContext) : KtDiagnosticsContainer() {
  private val renderer = MetroErrorMessages()

  // Common
  val FACTORY_MUST_HAVE_ONE_ABSTRACT_FUNCTION by
    compat.error2<KtClass, String, String>(NAME_IDENTIFIER)
  val METRO_DECLARATION_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val METRO_DECLARATION_VISIBILITY_ERROR by
    compat.error2<KtElement, String, String>(VISIBILITY_MODIFIER)
  val METRO_TYPE_PARAMETERS_ERROR by compat.error1<KtElement, String>(TYPE_PARAMETERS_LIST)
  val SUSPICIOUS_OBJECT_INJECTION_WARNING by
    compat.warning1<KtElement, String>(TYPE_PARAMETERS_LIST)
  val CONFLICTING_ANNOTATION_ROLES by compat.error2<KtElement, String, String>(NAME_IDENTIFIER)

  // DependencyGraph factory errors
  val GRAPH_CREATORS_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val GRAPH_CREATORS_VARARG_ERROR by compat.error1<KtElement, String>(PARAMETER_VARARG_MODIFIER)

  // DependencyGraph errors
  val DEPENDENCY_GRAPH_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val DEPENDENCY_GRAPH_MUTABLE_PROPERTY by compat.error1<KtElement, String>(VAL_OR_VAR_NODE)
  val SCOPED_GRAPH_ACCESSOR by compat.error0<KtElement>(NAME_IDENTIFIER)
  val SCOPED_GRAPH_FACTORY_PARAMETER by compat.error0<KtElement>(NAME_IDENTIFIER)
  val ADHOC_GRAPH_EXTENSION_FACTORY by compat.error0<KtElement>(NAME_IDENTIFIER)
  val SUSPICIOUS_MEMBER_INJECT_FUNCTION by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val UNUSED_GRAPH_INPUT_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val UNUSED_GRAPH_INPUT_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)

  // Inject constructor errors
  val SUGGEST_CLASS_INJECTION by compat.warning0<KtElement>(NAME_IDENTIFIER)

  // Inject/assisted constructor errors
  val AMBIGUOUS_INJECT_CONSTRUCTOR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val CANNOT_HAVE_MULTIPLE_INJECTED_CONSTRUCTORS by compat.error0<KtElement>(NAME_IDENTIFIER)
  val CANNOT_HAVE_INJECT_IN_MULTIPLE_TARGETS by compat.error0<KtElement>(NAME_IDENTIFIER)
  val ASSISTED_FACTORIES_CANNOT_BE_LAZY by compat.error2<KtElement, String, String>(NAME_IDENTIFIER)
  val ONLY_CLASSES_CAN_BE_INJECTED by compat.error0<KtElement>(NAME_IDENTIFIER)
  val ONLY_FINAL_AND_OPEN_CLASSES_CAN_BE_INJECTED by compat.error0<KtElement>(MODALITY_MODIFIER)
  val LOCAL_CLASSES_CANNOT_BE_INJECTED by compat.error0<KtElement>(NAME_IDENTIFIER)
  val INJECTED_CLASSES_MUST_BE_VISIBLE by compat.error1<KtElement, String>(VISIBILITY_MODIFIER)
  val PROVIDERS_OF_LAZY_MUST_BE_METRO_ONLY by
    compat.error2<KtElement, String, String>(NAME_IDENTIFIER)
  val SUSPEND_PROVIDERS_NOT_ENABLED by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val DERIVED_BINDINGS_NOT_ENABLED by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val UNSUPPORTED_SUSPEND_MAP_VALUE by compat.error1<KtElement, String>(NAME_IDENTIFIER)

  // Assisted factory/inject errors
  val ASSISTED_INJECTION_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val ASSISTED_INJECTION_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)

  // Provides errors
  val SCOPED_PROVIDES_SHOULD_BE_PRIVATE_ERROR by
    compat.error1<KtElement, String>(VISIBILITY_MODIFIER)
  val SCOPED_PROVIDES_SHOULD_BE_PRIVATE_WARNING by
    compat.warning1<KtElement, String>(VISIBILITY_MODIFIER)
  val PROVIDES_PROPERTIES_CANNOT_BE_PRIVATE by compat.error1<KtElement, String>(VISIBILITY_MODIFIER)
  val PROVIDES_COULD_BE_BINDS by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val PROVIDER_OVERRIDES by compat.error0<KtElement>(MODALITY_MODIFIER)
  val PROVIDES_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val PROVIDES_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val INLINE_PROVIDES_WARNING by compat.warning1<KtElement, String>(INLINE_FUN_MODIFIER)
  val REIFIED_PROVIDES_ERROR by compat.error1<KtElement, String>(INLINE_FUN_MODIFIER)
  val INLINABLE_PROVIDES_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val REDUNDANT_PROVIDES by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val CONFLICTING_PROVIDES_SCOPE by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val SUSPICIOUS_AGGREGATION_SCOPE by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val CONTRIBUTES_TO_COULD_BE_BINDING_CONTAINER by compat.warning0<KtElement>(NAME_IDENTIFIER)
  val BINDING_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val BINDS_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val INTRINSIC_BINDING_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val BINDS_OPTIONAL_OF_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val BINDS_OPTIONAL_OF_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val SUSPICIOUS_SET_INTO_SET by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val AGGREGATION_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val DEFAULT_BINDING_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val PRIVATE_CONTRIBUTION_ERROR by compat.error1<KtElement, String>(VISIBILITY_MODIFIER)
  val NON_PUBLIC_CONTRIBUTION_ERROR by compat.error1<KtElement, String>(VISIBILITY_MODIFIER)
  val NON_PUBLIC_CONTRIBUTION_WARNING by compat.warning1<KtElement, String>(VISIBILITY_MODIFIER)
  val EXPOSE_IMPL_TYPE_WITHOUT_CONTRIBUTION_PROVIDERS by
    compat.warning1<KtElement, String>(VISIBILITY_MODIFIER)
  val NON_EXPOSED_IMPL_TYPE by compat.warning1<KtElement, String>(VISIBILITY_MODIFIER)
  val CREATE_GRAPH_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val CREATE_DYNAMIC_GRAPH_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val AS_CONTRIBUTION_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MULTIBINDS_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MULTIBINDS_OVERRIDE_ERROR by compat.error0<KtElement>(OVERRIDE_MODIFIER)
  val UNSCOPED_LIFECYCLE_PARAMETER by compat.warning1<KtElement, String>()
  val CLOSE_ONLY_BINDING by compat.warning1<KtElement, String>()
  val SUSPICIOUS_UNUSED_MULTIBINDING by compat.warning1<KtElement, String>(OVERRIDE_MODIFIER)
  val MAP_KEY_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MAP_KEY_TYPE_PARAM_ERROR by compat.error1<KtElement, String>(TYPE_PARAMETERS_LIST)
  val MAP_KEY_IMPLICIT_CLASS_KEY_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MAP_KEY_REDUNDANT_IMPLICIT_CLASS_KEY by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val MAP_KEY_WITHOUT_CONTRIBUTES_INTO_MAP by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MAP_KEY_WITHOUT_INTO_MAP by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MEMBERS_INJECT_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MEMBERS_INJECT_STATUS_ERROR by compat.error1<KtElement, String>(MODALITY_MODIFIER)
  val MEMBERS_INJECT_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val MEMBERS_INJECT_RETURN_TYPE_WARNING by
    compat.warning1<KtElement, String>(DECLARATION_RETURN_TYPE)
  val MEMBERS_INJECT_TYPE_PARAMETERS_ERROR by compat.error1<KtElement, String>(TYPE_PARAMETERS_LIST)
  val DAGGER_REUSABLE_ERROR by compat.error0<KtElement>(NAME_IDENTIFIER)
  val DAGGER_LAZY_CLASS_KEY_ERROR by compat.error0<KtElement>(NAME_IDENTIFIER)
  val DAGGER_MODULE_SUBCOMPONENTS_WARNING by compat.warning0<KtElement>(NAME_IDENTIFIER)
  val FUNCTION_INJECT_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val FUNCTION_INJECT_TYPE_PARAMETERS_ERROR by
    compat.error1<KtElement, String>(TYPE_PARAMETERS_LIST)
  val BINDING_CONTAINER_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val PRIVATE_BINDING_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)

  val OPTIONAL_BINDING_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val OPTIONAL_BINDING_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)

  // Interop warnings
  val INTEROP_ANNOTATION_ARGS_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val INTEROP_ANNOTATION_ARGS_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)

  // Desugared provider diagnostics
  val DESUGARED_PROVIDER_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val DESUGARED_PROVIDER_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)

  // IR errors
  val GRAPH_DEPENDENCY_CYCLE by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val INCOMPATIBLE_OVERRIDES by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val INCOMPATIBLE_RETURN_TYPES by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MISSING_BINDING by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val DUPLICATE_BINDING by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val INCOMPATIBLE_SCOPE by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MISSING_RUNTIME_COROUTINES by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val DUPLICATE_MAP_KEY by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val INVALID_ASSISTED_BINDING by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val EMPTY_MULTIBINDING by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MULTIBINDING_CONFLICT by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val QUALIFIER_OVERRIDE_MISMATCH by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val UNPROCESSED_UPSTREAM_DECLARATION by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val SUSPEND_BINDING_FROM_NON_SUSPEND_ACCESSOR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val SUSPEND_BINDING_WRAPPED_IN_PROVIDER by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val SUSPEND_BINDING_WRAPPED_IN_LAZY by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val AMBIGUOUS_DERIVED_BINDING by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val DERIVED_BINDING_OVERLAP_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val DERIVED_BINDING_OVERLAP_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val DIVERGENT_DERIVED_BINDING by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MEMBER_INJECTION_OVER_SUSPEND_BINDING by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val ASSISTED_FACTORY_SUSPEND_REQUIRED by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val MULTIBINDING_OVER_SUSPEND_BINDINGS by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val METRO_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val METRO_TRACE_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val METRO_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val KNOWN_KOTLINC_BUG_ERROR by compat.error1<KtElement, String>(NAME_IDENTIFIER)
  val KNOWN_KOTLINC_BUG_WARNING by compat.warning1<KtElement, String>(NAME_IDENTIFIER)
  val SOURCELESS_METRO_ERROR by errorWithoutSource()
  val SOURCELESS_METRO_WARNING by warningWithoutSource()

  override fun getRendererFactory(): BaseDiagnosticRendererFactory = renderer

  private inner class MetroErrorMessages : BaseDiagnosticRendererFactory() {
    override val MAP by
      KtDiagnosticFactoryToRendererMap("Metro") { map ->
        map.apply {
          // Common errors
          put(
            FACTORY_MUST_HAVE_ONE_ABSTRACT_FUNCTION,
            "{0} must have exactly one abstract function but found {1}.",
            TO_STRING,
            TO_STRING,
          )
          put(
            LOCAL_CLASSES_CANNOT_BE_INJECTED,
            "Local classes cannot be annotated with @Inject or have @Inject-annotated constructors.",
          )
          put(METRO_DECLARATION_ERROR, "{0}", TO_STRING)
          put(METRO_DECLARATION_VISIBILITY_ERROR, "{0} must be {1}.", TO_STRING, STRING)
          put(METRO_TYPE_PARAMETERS_ERROR, "{0}", STRING)
          put(SUSPICIOUS_OBJECT_INJECTION_WARNING, "{0}", STRING)
          put(
            CONFLICTING_ANNOTATION_ROLES,
            "Annotation ''@{0}'' has conflicting Metro roles: {1}.",
            STRING,
            STRING,
          )

          // DependencyGraph creator errors
          put(GRAPH_CREATORS_ERROR, "{0}", STRING)
          put(GRAPH_CREATORS_VARARG_ERROR, "{0}", STRING)

          // DependencyGraph errors
          put(DEPENDENCY_GRAPH_ERROR, "{0}", STRING)
          put(DEPENDENCY_GRAPH_MUTABLE_PROPERTY, "{0}", STRING)
          put(
            SCOPED_GRAPH_ACCESSOR,
            "Graph accessor members cannot have scope annotations. Did you mean to use a qualifier annotation?",
          )
          put(
            SCOPED_GRAPH_FACTORY_PARAMETER,
            "Graph factory parameters should not have scope annotations. Inputs are implicitly scoped to the graph they are passed to.",
          )
          put(
            ADHOC_GRAPH_EXTENSION_FACTORY,
            "Ad-hoc graph extension factories are not supported in Metro. Use `@GraphExtension.Factory` instead.",
          )
          put(SUSPICIOUS_MEMBER_INJECT_FUNCTION, "{0}", STRING)
          put(UNUSED_GRAPH_INPUT_ERROR, "{0}", STRING)
          put(UNUSED_GRAPH_INPUT_WARNING, "{0}", STRING)

          // Inject Constructor errors
          put(
            SUGGEST_CLASS_INJECTION,
            "There is only one @Inject-annotated constructor. Consider moving the annotation to the class instead.",
          )

          // Inject/assisted Constructor errors
          put(AMBIGUOUS_INJECT_CONSTRUCTOR, "{0}", STRING)
          put(
            CANNOT_HAVE_MULTIPLE_INJECTED_CONSTRUCTORS,
            "Only one `@Inject` constructor is allowed.",
          )
          put(
            CANNOT_HAVE_INJECT_IN_MULTIPLE_TARGETS,
            "You should annotate either a class XOR constructor with `@Inject` but not both.",
          )
          put(
            ASSISTED_FACTORIES_CANNOT_BE_LAZY,
            "Metro does not support injecting Lazy<{0}> because {1} is an @AssistedFactory-annotated type.",
            STRING,
            STRING,
          )
          put(
            ONLY_CLASSES_CAN_BE_INJECTED,
            "Only classes can be annotated with @Inject or have @Inject-annotated constructors.",
          )
          put(
            ONLY_FINAL_AND_OPEN_CLASSES_CAN_BE_INJECTED,
            "Only final and open classes be annotated with @Inject or have @Inject-annotated constructors.",
          )
          put(INJECTED_CLASSES_MUST_BE_VISIBLE, "Injected classes must be {0}.", STRING)
          put(
            PROVIDERS_OF_LAZY_MUST_BE_METRO_ONLY,
            "Cannot mix intrinsic types across libraries for Provider<Lazy<T>> types. They must be dev.zacsweers.metro.Provider and kotlin.Lazy but found {0} and {1}.",
            STRING,
            STRING,
          )
          put(
            SUSPEND_PROVIDERS_NOT_ENABLED,
            "{0}",
            STRING,
          )
          put(DERIVED_BINDINGS_NOT_ENABLED, "{0}", STRING)
          put(
            UNSUPPORTED_SUSPEND_MAP_VALUE,
            "Map value `{0}` is not a supported suspend map value. Map values support suspension as `Map<K, suspend () -> V>` or `Map<K, SuspendProvider<V>>`. `SuspendLazy` and additional suspend-wrapper layers in map value position are unsupported.",
            STRING,
          )
          put(ASSISTED_INJECTION_ERROR, "{0}", STRING)
          put(ASSISTED_INJECTION_WARNING, "{0}", STRING)
          put(PROVIDES_ERROR, "{0}", STRING)
          put(PROVIDES_WARNING, "{0}", STRING)
          put(INLINE_PROVIDES_WARNING, "{0}", STRING)
          put(REIFIED_PROVIDES_ERROR, "{0}", STRING)
          put(INLINABLE_PROVIDES_WARNING, "{0}", STRING)
          put(REDUNDANT_PROVIDES, "{0}", STRING)
          put(CONFLICTING_PROVIDES_SCOPE, "{0}", STRING)
          put(SUSPICIOUS_AGGREGATION_SCOPE, "{0}", STRING)
          put(
            CONTRIBUTES_TO_COULD_BE_BINDING_CONTAINER,
            "Consider making this a binding container with `@BindingContainer` instead",
          )
          put(AGGREGATION_ERROR, "{0}", STRING)
          put(DEFAULT_BINDING_ERROR, "{0}", STRING)
          put(PRIVATE_CONTRIBUTION_ERROR, "{0}", STRING)
          put(NON_PUBLIC_CONTRIBUTION_ERROR, "{0}", STRING)
          put(NON_PUBLIC_CONTRIBUTION_WARNING, "{0}", STRING)
          put(EXPOSE_IMPL_TYPE_WITHOUT_CONTRIBUTION_PROVIDERS, "{0}", STRING)
          put(NON_EXPOSED_IMPL_TYPE, "{0}", STRING)
          put(CREATE_GRAPH_ERROR, "{0}", STRING)
          put(CREATE_DYNAMIC_GRAPH_ERROR, "{0}", STRING)
          put(AS_CONTRIBUTION_ERROR, "{0}", STRING)
          put(MEMBERS_INJECT_ERROR, "{0}", STRING)
          put(MEMBERS_INJECT_STATUS_ERROR, "{0}", STRING)
          put(MEMBERS_INJECT_WARNING, "{0}", STRING)
          put(MEMBERS_INJECT_RETURN_TYPE_WARNING, "{0}", STRING)
          put(MEMBERS_INJECT_TYPE_PARAMETERS_ERROR, "{0}", STRING)
          put(BINDING_ERROR, "{0}", STRING)
          put(BINDS_ERROR, "{0}", STRING)
          put(BINDS_OPTIONAL_OF_ERROR, "{0}", STRING)
          put(INTRINSIC_BINDING_ERROR, "{0}", STRING)
          put(BINDS_OPTIONAL_OF_WARNING, "{0}", STRING)
          put(SUSPICIOUS_SET_INTO_SET, "{0}", STRING)
          put(MULTIBINDS_ERROR, "{0}", STRING)
          put(MULTIBINDS_OVERRIDE_ERROR, "Multibinding contributors cannot be overrides.")
          put(UNSCOPED_LIFECYCLE_PARAMETER, "{0}", STRING)
          put(CLOSE_ONLY_BINDING, "{0}", STRING)
          put(SUSPICIOUS_UNUSED_MULTIBINDING, "{0}", STRING)
          put(MAP_KEY_ERROR, "{0}", STRING)
          put(MAP_KEY_TYPE_PARAM_ERROR, "{0}", STRING)
          put(MAP_KEY_IMPLICIT_CLASS_KEY_ERROR, "{0}", STRING)
          put(MAP_KEY_REDUNDANT_IMPLICIT_CLASS_KEY, "{0}", STRING)
          put(MAP_KEY_WITHOUT_CONTRIBUTES_INTO_MAP, "{0}", STRING)
          put(MAP_KEY_WITHOUT_INTO_MAP, "{0}", STRING)
          put(PROVIDES_COULD_BE_BINDS, "{0}", STRING)
          put(SCOPED_PROVIDES_SHOULD_BE_PRIVATE_ERROR, "{0}", STRING)
          put(SCOPED_PROVIDES_SHOULD_BE_PRIVATE_WARNING, "{0}", STRING)
          put(PROVIDES_PROPERTIES_CANNOT_BE_PRIVATE, "{0}", STRING)
          put(FUNCTION_INJECT_ERROR, "{0}", STRING)
          put(FUNCTION_INJECT_TYPE_PARAMETERS_ERROR, "{0}", STRING)
          put(BINDING_CONTAINER_ERROR, "{0}", STRING)
          put(PRIVATE_BINDING_ERROR, "{0}", STRING)
          put(OPTIONAL_BINDING_WARNING, "{0}", STRING)
          put(OPTIONAL_BINDING_ERROR, "{0}", STRING)
          put(INTEROP_ANNOTATION_ARGS_ERROR, "{0}", STRING)
          put(INTEROP_ANNOTATION_ARGS_WARNING, "{0}", STRING)
          put(DESUGARED_PROVIDER_ERROR, "{0}", STRING)
          put(DESUGARED_PROVIDER_WARNING, "{0}", STRING)
          put(
            PROVIDER_OVERRIDES,
            "Do not override `@Provides` declarations. Consider using `@ContributesTo.replaces`, `@ContributesBinding.replaces`, and `@DependencyGraph.excludes` instead.",
          )
          put(
            DAGGER_REUSABLE_ERROR,
            "Dagger's `@Reusable` is not supported in Metro. See https://zacsweers.github.io/metro/latest/faq#why-doesnt-metro-support-reusable for more information.",
          )
          put(
            DAGGER_LAZY_CLASS_KEY_ERROR,
            "Dagger's `@LazyClassKey` is not supported in Metro. Use `@ClassKey` instead.",
          )
          put(
            DAGGER_MODULE_SUBCOMPONENTS_WARNING,
            "Dagger's `Module.subcomponents` is ignored by Metro in interop. Expose an accessor for the subcomponent (or its `@Subcomponent.Factory`) on the parent graph, or contribute its factory via `@ContributesTo(<parent scope>::class)`.",
          )

          // IR diagnostics
          put(METRO_ERROR, "{0}", TO_STRING)
          put(METRO_TRACE_ERROR, "{0}", TO_STRING)
          put(METRO_WARNING, "{0}", TO_STRING)
          put(KNOWN_KOTLINC_BUG_ERROR, "{0}", TO_STRING)
          put(KNOWN_KOTLINC_BUG_WARNING, "{0}", TO_STRING)
          put(SOURCELESS_METRO_ERROR, "{0}")
          put(SOURCELESS_METRO_WARNING, "{0}")
          put(GRAPH_DEPENDENCY_CYCLE, "{0}", TO_STRING)
          put(INCOMPATIBLE_OVERRIDES, "{0}", TO_STRING)
          put(INCOMPATIBLE_RETURN_TYPES, "{0}", TO_STRING)
          put(MISSING_BINDING, "{0}", TO_STRING)
          put(DUPLICATE_BINDING, "{0}", TO_STRING)
          put(INCOMPATIBLE_SCOPE, "{0}", TO_STRING)
          put(MISSING_RUNTIME_COROUTINES, "{0}", TO_STRING)
          put(DUPLICATE_MAP_KEY, "{0}", TO_STRING)
          put(INVALID_ASSISTED_BINDING, "{0}", TO_STRING)
          put(EMPTY_MULTIBINDING, "{0}", TO_STRING)
          put(MULTIBINDING_CONFLICT, "{0}", TO_STRING)
          put(QUALIFIER_OVERRIDE_MISMATCH, "{0}", TO_STRING)
          put(UNPROCESSED_UPSTREAM_DECLARATION, "{0}", TO_STRING)
          put(SUSPEND_BINDING_FROM_NON_SUSPEND_ACCESSOR, "{0}", TO_STRING)
          put(SUSPEND_BINDING_WRAPPED_IN_PROVIDER, "{0}", TO_STRING)
          put(SUSPEND_BINDING_WRAPPED_IN_LAZY, "{0}", TO_STRING)
          put(AMBIGUOUS_DERIVED_BINDING, "{0}", TO_STRING)
          put(DERIVED_BINDING_OVERLAP_ERROR, "{0}", STRING)
          put(DERIVED_BINDING_OVERLAP_WARNING, "{0}", STRING)
          put(DIVERGENT_DERIVED_BINDING, "{0}", TO_STRING)
          put(MEMBER_INJECTION_OVER_SUSPEND_BINDING, "{0}", TO_STRING)
          put(ASSISTED_FACTORY_SUSPEND_REQUIRED, "{0}", TO_STRING)
          put(MULTIBINDING_OVER_SUSPEND_BINDINGS, "{0}", TO_STRING)
        }
      }
  }
}

internal fun AbstractKtDiagnosticFactory.asSourcelessFactory(): KtSourcelessDiagnosticFactory {
  return KtSourcelessDiagnosticFactory(name, severity, rendererFactory)
}

context(context: CheckerContext)
internal val metroDiagnostics: MetroDiagnostics
  get() = context.session.metroFirBuiltIns.diagnostics
