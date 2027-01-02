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
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotation
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotationValue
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
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

/** Only use explicit annotation imports at file scope. Nested declarations can shadow them. */
internal fun KtFile.explicitAnnotationImports(ids: Set<ClassId>): Map<String, ClassId> {
  val byName = ids.associateBy { it.asSingleFqName() }
  return buildMap {
    for (directive in importDirectives) {
      ProgressManager.checkCanceled()
      if (directive.isAllUnder) {
        continue
      }

      val id = byName[directive.importedFqName] ?: continue
      put(directive.aliasName ?: id.shortClassName.asString(), id)
    }
  }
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
  isClassContribution: Boolean = this.isClassContribution,
  hintAvailability: HintAvailability? = null,
  ownerDependency: KaContextualTypeKey? = null,
  key: KaTypeKey = this.key,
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
        isClassContribution = isClassContribution,
        isParameterlessBinds = isParameterlessBinds,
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

/** Whether the parameter's enclosing function returns a graph extension. */
internal fun KaSession.returnsGraphExtension(
  parameter: KtParameter,
  options: MetroOptions,
): Boolean {
  val function = parameter.ownerFunction as? KtNamedFunction ?: return false
  val symbol = function.symbol as? KaNamedFunctionSymbol ?: return false
  val type = symbol.returnType.fullyExpandedType as? KaClassType ?: return false
  return type.symbol.hasAnyAnnotation(options.graphExtensionAnnotations)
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

/** Repeated annotations can replace different contributions in each scope. */
internal fun KaAnnotated.replacementsByScope(options: MetroOptions): Map<ClassId, Set<ClassId>> {
  return buildMap {
    fun addReplacements(annotation: KaAnnotation) {
      val targets = classListArgument(annotation, "replaces")
      if (targets.isEmpty()) {
        return
      }

      for (scope in annotationScopeKeys(annotation)) {
        put(scope, get(scope).orEmpty() + targets)
      }
    }

    for (annotation in annotations) {
      val id = annotation.classId ?: continue
      if (id in options.allContributesAnnotations) {
        addReplacements(annotation)
        continue
      }

      // JVM libraries can wrap repeated annotations in the annotation's nested Container.
      val outer = id.outerClassId ?: continue
      if (
        outer !in options.allContributesAnnotations || id.shortClassName.asString() != "Container"
      ) {
        continue
      }

      val value = annotation.arguments.singleOrNull()?.expression as? KaAnnotationValue.ArrayValue
      for (element in value?.values.orEmpty()) {
        val nested = (element as? KaAnnotationValue.NestedAnnotationValue)?.annotation ?: continue
        if (nested.classId == outer) {
          addReplacements(nested)
        }
      }
    }
  }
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
  return classSymbol.hasAnyAnnotation(options.injectLikeAnnotations)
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
 * Checks for optional markers such as `@OptionalBinding` and `@OptionalDependency`. A property can
 * carry `@OptionalBinding` on its getter. `REQUIRE_OPTIONAL_BINDING` requires a marker. `DEFAULT`
 * also accepts parameters with defaults. `DISABLED` ignores both.
 */
internal fun KaCallableSymbol.isOptionalConsumer(options: MetroOptions): Boolean {
  val behavior = options.optionalBindingBehavior
  if (behavior == OptionalBindingBehavior.DISABLED) {
    return false
  }

  if (hasBindingAnnotation(options.optionalBindingAnnotations)) {
    return true
  }

  val parameter = this as? KaValueParameterSymbol ?: return false
  return !behavior.requiresAnnotatedParameters && parameter.hasDefaultValue
}

internal fun KtCallableDeclaration.isAnnotatedWithAny(classIds: Set<ClassId>): Boolean {
  // Cheap PSI pre-check by short name only; used to avoid registering @Binds params as consumers
  // twice (the analysis-verified path already handles them).
  val shortNames = classIds.mapToSet { it.shortClassName.asString() }
  return annotationEntries.any { it.shortName?.asString() in shortNames }
}
