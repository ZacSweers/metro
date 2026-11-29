// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.index

import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.SmartPsiElementPointer
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.OptionalBindingBehavior
import dev.zacsweers.metro.compiler.flatMapToSet
import dev.zacsweers.metro.compiler.mapToSet
import dev.zacsweers.metro.idea.annotationScopeKeys
import dev.zacsweers.metro.idea.classLiteralClassId
import dev.zacsweers.metro.idea.hasAnyAnnotation
import dev.zacsweers.metro.idea.model.GraphDeclarationId
import dev.zacsweers.metro.idea.model.HintAvailability
import dev.zacsweers.metro.idea.model.KaBinding
import dev.zacsweers.metro.idea.model.KaContextualTypeKey
import dev.zacsweers.metro.idea.model.KaTypeKey
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotated
import org.jetbrains.kotlin.analysis.api.symbols.KaCallableSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaClassSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedClassSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedFunctionSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaValueParameterSymbol
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtConstructor
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

internal fun shortNames(classIds: Set<ClassId>): Set<String> {
  return classIds.mapToSet { it.shortClassName.asString() }
}

/** The immediate origin owns a generated contribution even when it has an origin of its own. */
internal fun KaClassSymbol.originClassId(options: MetroOptions): ClassId? {
  val annotation = annotations.firstOrNull { it.classId in options.originAnnotations }
  val value = annotation?.arguments?.firstOrNull { it.name.asString() == "value" } ?: return null
  return classLiteralClassId(value.expression)
}

/** Records origin aliases in nearest-first order and tracks their files for cache invalidation. */
internal fun KaSession.contributionOriginClassIds(
  classSymbol: KaNamedClassSymbol,
  options: MetroOptions,
  recordFile: (PsiFile) -> Unit,
): Set<ClassId> {
  val origins = linkedSetOf<ClassId>()
  val visited = mutableSetOf(classSymbol.classId)
  var current: KaClassSymbol = classSymbol
  while (true) {
    ProgressManager.checkCanceled()
    val originClassId = current.originClassId(options) ?: break
    // Broken or cyclic generated origins still retain every alias we've already resolved.
    if (!visited.add(originClassId)) {
      break
    }
    origins += originClassId
    val origin = findClass(originClassId) ?: break
    origin.psi?.containingFile?.let(recordFile)
    current = origin
  }
  return origins
}

/**
 * Builds a [KaBinding] from a [BindingData], anchoring it at [pointer]. Callers override only the
 * fields that differ from the computed data, such as contribution-derived origin and scopes.
 */
internal fun BindingData.toKaBinding(
  pointer: SmartPsiElementPointer<out PsiElement>,
  containerId: ClassId? = null,
  includedContainerKey: KaTypeKey? = null,
  ownerGraphId: GraphDeclarationId? = null,
  originClassId: ClassId? = this.originClassId,
  implementationName: String? = this.implementationName,
  replaces: Set<ClassId> = this.replaces,
  contributionScopes: Set<ClassId> = this.contributionScopes,
  priority: Int = this.priority,
  priorityFromAnvilRank: Boolean = this.priorityFromAnvilRank,
  isClassContribution: Boolean = this.isClassContribution,
  hintAvailability: HintAvailability? = null,
  ownerDependency: KaContextualTypeKey? = null,
  /** See [KaBinding.BoundInstance.isImplicitExtensionInput]. */
  isImplicitExtensionInput: Boolean = false,
): KaBinding {
  return when (kind) {
    BindingData.Kind.CONSTRUCTOR_INJECTED ->
      KaBinding.ConstructorInjected(
        pointer = pointer,
        typeKey = key,
        scope = scope,
        implementationName = implementationName,
        originClassId = originClassId,
        replaces = replaces,
        contributionScopes = contributionScopes,
        constructorDependencies = constructorDependencies,
        memberDependencies = memberDependencies,
        memberInjectionOwnerIds = memberInjectionOwnerIds,
        hintAvailability = hintAvailability,
        isAssisted = isAssisted,
      )
    BindingData.Kind.PROVIDED ->
      KaBinding.Provided(
        pointer = pointer,
        typeKey = key,
        scope = scope,
        implementationName = implementationName,
        multibindingContribution = multibindingContribution,
        mapKey = mapKey,
        originClassId = originClassId,
        containerId = containerId,
        includedContainerKey = includedContainerKey,
        ownerGraphId = ownerGraphId,
        replaces = replaces,
        contributionScopes = contributionScopes,
        priority = priority,
        priorityFromAnvilRank = priorityFromAnvilRank,
        isClassContribution = isClassContribution,
        memberInjectionOwnerIds = memberInjectionOwnerIds,
        dependencies = listOfNotNull(ownerDependency) + dependencies,
        isSuspend = isSuspend,
        hintAvailability = hintAvailability,
        isGraphPrivate = isGraphPrivate,
        genericSignature = genericSignature,
      )
    BindingData.Kind.ALIAS ->
      KaBinding.Alias(
        pointer = pointer,
        typeKey = key,
        consumedKey = consumedKey,
        scope = scope,
        implementationName = implementationName,
        multibindingContribution = multibindingContribution,
        mapKey = mapKey,
        originClassId = originClassId,
        containerId = containerId,
        includedContainerKey = includedContainerKey,
        ownerGraphId = ownerGraphId,
        replaces = replaces,
        contributionScopes = contributionScopes,
        priority = priority,
        priorityFromAnvilRank = priorityFromAnvilRank,
        isClassContribution = isClassContribution,
        hintAvailability = hintAvailability,
        isGraphPrivate = isGraphPrivate,
        genericSignature = genericSignature,
      )
    BindingData.Kind.MULTIBINDING ->
      KaBinding.Multibinding(
        pointer = pointer,
        typeKey = key,
        scope = scope,
        originClassId = originClassId,
        containerId = containerId,
        includedContainerKey = includedContainerKey,
        ownerGraphId = ownerGraphId,
        replaces = replaces,
        contributionScopes = contributionScopes,
        allowEmpty = allowEmpty,
        metroMultibindsAnnotation = metroMultibindsAnnotation,
        hintAvailability = hintAvailability,
        isGraphPrivate = isGraphPrivate,
      )
    BindingData.Kind.BOUND_INSTANCE ->
      KaBinding.BoundInstance(
        pointer = pointer,
        typeKey = key,
        containerId = containerId,
        ownerGraphId = ownerGraphId,
        isGraphPrivate = isGraphPrivate,
        isImplicitExtensionInput = isImplicitExtensionInput,
      )
    BindingData.Kind.CUSTOM_WRAPPER ->
      KaBinding.CustomWrapper(
        pointer = pointer,
        typeKey = key,
        wrappedContextKey = dependencies.single(),
        implementationName = implementationName,
        originClassId = originClassId,
        containerId = containerId,
        includedContainerKey = includedContainerKey,
        ownerGraphId = ownerGraphId,
        replaces = replaces,
        contributionScopes = contributionScopes,
        hintAvailability = hintAvailability,
        isGraphPrivate = isGraphPrivate,
      )
  }
}

/**
 * The graph an instance binding (a `@Provides` factory parameter) belongs to: the factory's
 * enclosing graph when the factory is nested, otherwise the graph type the factory's creator
 * function returns (top-level `createGraphFactory`-style factories).
 */
internal fun KaSession.instanceBindingContainerId(parameter: KtParameter): ClassId? {
  val createFunction = parameter.ownerFunction as? KtNamedFunction ?: return null
  val factory = createFunction.containingClassOrObject
  factory?.containingClassOrObject?.getClassId()?.let {
    return it
  }
  val returnType = (createFunction.symbol as? KaNamedFunctionSymbol)?.returnType?.fullyExpandedType
  (returnType as? KaClassType)?.classId?.let {
    return it
  }
  return factory?.getClassId()
}

/**
 * Returns the extension created by [parameter]'s function when that function is an implicit
 * extension creator, like `fun createChild(@Provides input: String): ChildGraph` on a parent graph.
 * Returns null for factory functions, including graph overrides of an extension factory's SAM.
 */
internal fun KaSession.implicitExtensionCreatorTarget(
  parameter: KtParameter,
  options: MetroOptions,
): ClassId? {
  val function = parameter.ownerFunction as? KtNamedFunction ?: return null
  val owner = function.containingClassOrObject ?: return null
  val factoryAnnotations =
    options.dependencyGraphFactoryAnnotations + options.graphExtensionFactoryAnnotations
  if (owner.symbol.hasAnyAnnotation(factoryAnnotations)) {
    return null
  }

  val functionSymbol = function.symbol as? KaNamedFunctionSymbol ?: return null
  val returnType = functionSymbol.returnType.fullyExpandedType as? KaClassType ?: return null
  if (!returnType.symbol.hasAnyAnnotation(options.graphExtensionAnnotations)) {
    return null
  }

  for (overridden in functionSymbol.allOverriddenSymbols) {
    val overriddenOwner = overridden.callableId?.classId?.let(::findClass) ?: continue
    if (overriddenOwner.hasAnyAnnotation(factoryAnnotations)) {
      return null
    }
  }

  return returnType.classId
}

/**
 * Scope class ids from [this@scopeKeysFor]'s annotations matching [annotationClassIds], or null
 * when none of the annotations are present.
 */
internal fun KaAnnotated.scopeKeys(annotationClassIds: Set<ClassId>): Set<ClassId>? {
  val annotations = annotations.filter { it.classId in annotationClassIds }
  if (annotations.isEmpty()) return null
  return annotations.flatMapToSet { annotationScopeKeys(it) }
}

/**
 * Whether the class itself, rather than one of its constructors, carries inject semantics. Both
 * inject-constructor selectors below and in BindingExtraction share this decision. They keep their
 * own symbol access (PSI vs member scope) but must agree on it and on preferring an annotated
 * constructor over the primary one.
 */
internal fun KaSession.hasClassLevelInject(
  classSymbol: KaNamedClassSymbol,
  options: MetroOptions,
): Boolean {
  return classSymbol.hasAnyAnnotation(options.allInjectAnnotations) ||
    (options.contributesAsInject &&
      classSymbol.annotations.any { it.classId in bindingContributionAnnotations(options) })
}

internal fun KaSession.findInjectConstructor(
  ktClass: KtClassOrObject,
  classSymbol: KaNamedClassSymbol,
  options: MetroOptions,
): KtConstructor<*>? {
  // Non-injectable kinds have no graph-resolved constructor, so they originate no consumers.
  if (!classSymbol.isInjectableKind()) return null
  val classLevel = hasClassLevelInject(classSymbol, options)
  val constructors = listOfNotNull(ktClass.primaryConstructor) + ktClass.secondaryConstructors
  val annotatedConstructor = constructors.firstOrNull { ctor ->
    ctor.symbol.hasAnyAnnotation(options.allInjectAnnotations)
  }
  return annotatedConstructor ?: if (classLevel) ktClass.primaryConstructor else null
}

/**
 * Whether a consumer permits absence: a native `@OptionalBinding`/`@OptionalDependency` marker, or
 * a defaulted parameter under `DEFAULT` behavior. Under `REQUIRE_OPTIONAL_BINDING` only the
 * annotation counts; `DISABLED` never treats a site as optional.
 */
internal fun KaCallableSymbol.isOptionalConsumer(options: MetroOptions): Boolean {
  val behavior = options.optionalBindingBehavior
  if (behavior == OptionalBindingBehavior.DISABLED) return false
  if (hasAnyAnnotation(options.optionalBindingAnnotations)) return true
  if (!behavior.requiresAnnotatedParameters) {
    return (this as? KaValueParameterSymbol)?.hasDefaultValue == true
  }
  return false
}

internal fun KtCallableDeclaration.isAnnotatedWithAny(classIds: Set<ClassId>): Boolean {
  // Cheap PSI pre-check by short name only; used to avoid registering @Binds params as consumers
  // twice (the analysis-verified path already handles them).
  val shortNames = classIds.mapToSet { it.shortClassName.asString() }
  return annotationEntries.any { it.shortName?.asString() in shortNames }
}
