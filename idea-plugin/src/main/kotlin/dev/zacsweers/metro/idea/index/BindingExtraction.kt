// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.index

import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.SmartPointerManager
import com.intellij.psi.SmartPsiElementPointer
import dev.zacsweers.metro.compiler.AnnotationSite
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.compiler.graph.BoundTypeResolution
import dev.zacsweers.metro.compiler.graph.computeMultibindingId
import dev.zacsweers.metro.compiler.graph.createMapBindingId
import dev.zacsweers.metro.compiler.graph.generatedMultibindingElementId
import dev.zacsweers.metro.compiler.graph.identity.Nullability
import dev.zacsweers.metro.compiler.graph.identity.TypeArgumentIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import dev.zacsweers.metro.compiler.graph.multibindingElementId
import dev.zacsweers.metro.compiler.graph.resolveImplicitBoundType
import dev.zacsweers.metro.idea.annotationScopeKeys
import dev.zacsweers.metro.idea.checkCanceledEvery
import dev.zacsweers.metro.idea.classLiteralClassId
import dev.zacsweers.metro.idea.forEachBindingAnnotation
import dev.zacsweers.metro.idea.hasAnyAnnotation
import dev.zacsweers.metro.idea.model.ContributionEntry
import dev.zacsweers.metro.idea.model.GenericBindingSignature
import dev.zacsweers.metro.idea.model.GenericTypeParameter
import dev.zacsweers.metro.idea.model.KaAnnotationSnapshot
import dev.zacsweers.metro.idea.model.KaAnnotationValueSnapshot
import dev.zacsweers.metro.idea.model.KaBinding
import dev.zacsweers.metro.idea.model.KaContextualTypeKey
import dev.zacsweers.metro.idea.model.KaMapKey
import dev.zacsweers.metro.idea.model.KaTypeKey
import dev.zacsweers.metro.idea.model.MultibindingContribution
import dev.zacsweers.metro.idea.qualifierAnnotation
import dev.zacsweers.metro.idea.scopeAnnotation
import dev.zacsweers.metro.idea.toKaAnnotationSnapshot
import org.jetbrains.kotlin.analysis.api.KaExperimentalApi
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotated
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotation
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotationValue
import org.jetbrains.kotlin.analysis.api.signatures.KaCallableSignature
import org.jetbrains.kotlin.analysis.api.signatures.KaFunctionSignature
import org.jetbrains.kotlin.analysis.api.symbols.KaCallableSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaClassKind
import org.jetbrains.kotlin.analysis.api.symbols.KaClassSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaConstructorSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaContextParameterSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaKotlinPropertySymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedClassSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedFunctionSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaPropertySymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaSymbolModality
import org.jetbrains.kotlin.analysis.api.symbols.KaSymbolOrigin
import org.jetbrains.kotlin.analysis.api.symbols.KaValueParameterSymbol
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.analysis.api.types.KaType
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.StandardClassIds
import org.jetbrains.kotlin.psi.KtAnnotationEntry
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtConstructor
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPropertyAccessor
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

private val DAGGER_MULTIBINDS = ClassId.fromString("dagger.multibindings/Multibinds")
internal val JAVA_OPTIONAL_CLASS_ID = ClassId.fromString("java/util/Optional")

private val COLLECTION_LIKE_CLASS_IDS =
  setOf(
    StandardClassIds.Set,
    StandardClassIds.Collection,
    StandardClassIds.List,
    StandardClassIds.Iterable,
  )

internal fun KaAnnotation.intArgument(name: String): Int? {
  val argument = arguments.firstOrNull { it.name.asString() == name } ?: return null
  return (argument.expression as? KaAnnotationValue.ConstantValue)?.value?.value as? Int
}

private fun KaAnnotation.priority(options: MetroOptions, origin: KaSymbolOrigin): Int {
  // The library scanner reads the priority from each generated function.
  if (origin == KaSymbolOrigin.LIBRARY) {
    return Int.MIN_VALUE
  }

  val priority = intArgument("priority")
  if (priority != null) {
    return priority
  }

  if (!options.enableDaggerAnvilInterop) {
    return Int.MIN_VALUE
  }

  return intArgument("rank") ?: Int.MIN_VALUE
}

private fun KaAnnotation.multibindingPriority(
  options: MetroOptions,
  origin: KaSymbolOrigin,
  isMap: Boolean,
): Int =
  if (isMap) {
    priority(options, origin)
  } else {
    Int.MIN_VALUE
  }

/** Kotlin Inject Anvil routes binding contributions with this flag into a set instead. */
private fun KaAnnotation.isMultibindingContribution(): Boolean {
  return booleanArgument("multibinding")
}

/** Anvil contributions can suppress the qualifier on the bound type or declaration. */
private fun KaSession.contributionQualifier(
  annotation: KaAnnotation,
  boundType: KaAnnotated?,
  qualifier: KaAnnotationSnapshot?,
  options: MetroOptions,
): KaAnnotationSnapshot? {
  if (annotation.booleanArgument("ignoreQualifier")) {
    return null
  }

  return boundType?.let { qualifierAnnotation(it, options) } ?: qualifier
}

private fun KaAnnotation.booleanArgument(name: String): Boolean {
  val argument = arguments.firstOrNull { it.name.asString() == name } ?: return false
  val value = (argument.expression as? KaAnnotationValue.ConstantValue)?.value?.value
  return value == true
}

/** Only ordinary contributed interfaces become generated graph supertypes. */
internal fun KaNamedClassSymbol.contributionKind(options: MetroOptions): ContributionEntry.Kind {
  if (hasAnyAnnotation(options.bindingContainerAnnotations)) {
    return ContributionEntry.Kind.BINDING_CONTAINER
  }
  if (classKind == KaClassKind.INTERFACE && hasAnyAnnotation(options.contributesToAnnotations)) {
    return ContributionEntry.Kind.GRAPH_INTERFACE
  }
  return ContributionEntry.Kind.OTHER
}

/**
 * Mirrors the compiler's `findInjectConstructorsImpl`: only regular (non-sealed, non-abstract)
 * classes are constructor-injectable, regardless of where the inject annotation sits.
 */
internal fun KaNamedClassSymbol.isInjectableKind(): Boolean {
  return classKind == KaClassKind.CLASS &&
    (modality == KaSymbolModality.FINAL || modality == KaSymbolModality.OPEN)
}

/** A callable parameter paired with its use-site-substituted type. */
internal class CallableParameterView(val symbol: KaCallableSymbol, val returnType: KaType)

/** A callable declaration paired with the types substituted for one concrete receiver type. */
internal class CallableBindingView(
  val symbol: KaCallableSymbol,
  val returnType: KaType,
  val receiver: CallableParameterView?,
  val valueParameters: List<CallableParameterView>,
  contextParameters: List<CallableParameterView>,
) {
  /** Context parameters come before value parameters, like in the source declaration. */
  val dependencyParameters: List<CallableParameterView> = contextParameters + valueParameters
}

/** Records the annotation declarations read by the file shard that owns a key. */
internal typealias AnnotationDependencyRecorder = KaSession.(KaAnnotated, PsiElement?) -> Unit

/** A binding can cache its inputs even when those inputs have no independent consumer. */
internal fun KaSession.recordInputAnnotations(
  callable: CallableBindingView,
  recordAnnotations: AnnotationDependencyRecorder,
) {
  callable.receiver?.symbol?.let { recordAnnotations(this, it, it.psi) }
  for (parameter in callable.dependencyParameters) {
    recordAnnotations(this, parameter.symbol, parameter.symbol.psi)
  }
}

/** Checks whether a callable belongs to its enclosing class's static scope. */
internal fun KaSession.isStaticMember(symbol: KaCallableSymbol): Boolean {
  val declaration = symbol.psi as? KtCallableDeclaration ?: return false
  val owner = declaration.containingClassOrObject?.symbol as? KaClassSymbol ?: return false
  val name = declaration.nameAsName ?: return false
  return owner.staticDeclaredMemberScope.callables(name).any { it == symbol }
}

/**
 * Named functions and Kotlin properties expose context parameters across supported IDE versions.
 */
internal fun KaCallableSymbol.bindingContextParameters(): List<KaContextParameterSymbol> =
  when (this) {
    is KaNamedFunctionSymbol -> contextParameters
    is KaKotlinPropertySymbol -> contextParameters
    else -> emptyList()
  }

internal fun callableBindingView(symbol: KaCallableSymbol): CallableBindingView {
  val receiver = symbol.receiverParameter?.let { CallableParameterView(it, it.returnType) }
  val contextParameters =
    symbol.bindingContextParameters().map { CallableParameterView(it, it.returnType) }
  val valueParameters =
    (symbol as? KaNamedFunctionSymbol)?.valueParameters.orEmpty().map {
      CallableParameterView(it, it.returnType)
    }
  return CallableBindingView(
    symbol = symbol,
    returnType = symbol.returnType,
    receiver = receiver,
    valueParameters = valueParameters,
    contextParameters = contextParameters,
  )
}

/** Identify the original declaration even when a graph specializes an inherited member. */
private fun KaSession.callableElementId(symbol: KaCallableSymbol): String? {
  val id = symbol.callableId ?: return null
  val owner = id.classId?.asSingleFqName() ?: id.packageName

  // Kotlin IR orders dispatch, context and extension receivers before the value parameters.
  val parameters = buildList {
    // A member's dispatch receiver is its containing class's own type, including for fake
    // overrides.
    val owner = symbol.containingDeclaration as? KaClassSymbol
    if (owner != null) {
      add(typeIdentity(owner.defaultType))
    }

    for (parameter in symbol.bindingContextParameters()) {
      add(typeIdentity(parameter.returnType))
    }

    symbol.receiverParameter?.let { add(typeIdentity(it.returnType)) }
    for (parameter in (symbol as? KaNamedFunctionSymbol)?.valueParameters.orEmpty()) {
      add(typeIdentity(parameter.returnType))
    }
  }

  return multibindingElementId(
    owner = owner,
    name = id.callableName,
    isProperty = symbol is KaPropertySymbol,
    isSuspend = (symbol as? KaNamedFunctionSymbol)?.isSuspend == true,
    parameterTypes = parameters,
    returnType = typeIdentity(symbol.returnType),
  )
}

/** Unwraps fake overrides for source metadata while retaining [signature]'s substituted types. */
internal fun KaSession.callableBindingView(
  signature: KaCallableSignature<*>,
): CallableBindingView? {
  val sourceSymbol = signature.symbol.fakeOverrideOriginal
  val sourceParameters = (sourceSymbol as? KaNamedFunctionSymbol)?.valueParameters.orEmpty()
  val signatureParameters = (signature as? KaFunctionSignature<*>)?.valueParameters.orEmpty()
  if (sourceParameters.size != signatureParameters.size) {
    return null
  }

  val receiver =
    sourceSymbol.receiverParameter?.let { sourceReceiver ->
      val receiverType = signature.receiverType ?: return@let null
      CallableParameterView(sourceReceiver, receiverType)
    }
  val valueParameters = signatureParameters.mapIndexed { index, parameter ->
    CallableParameterView(sourceParameters[index], parameter.returnType)
  }
  val sourceContextParameters = sourceSymbol.bindingContextParameters()
  val signatureContextParameters = signature.contextParameters
  if (sourceContextParameters.size != signatureContextParameters.size) {
    return null
  }
  val contextParameters = signatureContextParameters.mapIndexed { index, parameter ->
    CallableParameterView(sourceContextParameters[index], parameter.returnType)
  }
  return CallableBindingView(
    symbol = sourceSymbol,
    returnType = signature.returnType,
    receiver = receiver,
    valueParameters = valueParameters,
    contextParameters = contextParameters,
  )
}

/** Resolves an assisted factory's SAM for the concrete type requested by its graph. */
internal fun KaSession.assistedFactoryFunction(factoryType: KaClassType): CallableBindingView? {
  val scope = factoryType.scope ?: return null
  var signature: KaFunctionSignature<*>? = null
  for ((index, candidate = value) in scope.getCallableSignatures().withIndex()) {
    checkCanceledEvery(index)
    if (candidate !is KaFunctionSignature<*>) continue
    val symbol = candidate.symbol
    if (symbol !is KaNamedFunctionSymbol || symbol.modality != KaSymbolModality.ABSTRACT) continue
    if (signature != null) return null
    signature = candidate
  }
  val factorySignature = signature ?: return null
  return callableBindingView(factorySignature)
}

/**
 * Resolves the map key of an `@IntoMap` contribution from its map key annotation, mirroring the
 * compiler's `mapKeyType`: the annotation's single member type when the `@MapKey` meta-annotation
 * has `unwrapValue = true` (the default), otherwise the annotation type itself. Class contributions
 * also resolve implicit `Nothing::class` keys to their actual implementation.
 */
internal fun KaSession.mapKeyInfo(
  annotated: KaAnnotated,
  options: MetroOptions,
  implicitClassId: ClassId? = null,
): KaMapKey? {
  for ((index, annotation = value) in annotated.annotations.withIndex()) {
    checkCanceledEvery(index)
    val key = mapKeyInfo(annotation, options, implicitClassId)
    if (key != null) {
      return key
    }
  }

  return null
}

private fun KaSession.mapKeyInfo(
  annotation: KaAnnotation,
  options: MetroOptions,
  implicitClassId: ClassId? = null,
  requireExplicitClassKey: Boolean = false,
): KaMapKey? {
  val classId = annotation.classId ?: return null
  val annotationClass = findClass(classId) as? KaNamedClassSymbol ?: return null
  val mapKeyMeta =
    annotationClass.annotations.firstOrNull { it.classId in options.mapKeyAnnotations }
      ?: return null
  if (requireExplicitClassKey && mapKeyMeta.booleanArgument("implicitClassKey")) {
    val value = annotation.arguments.singleOrNull()?.expression ?: return null
    val explicitClass = classLiteralClassId(value) ?: return null
    if (explicitClass == StandardClassIds.Nothing) {
      return null
    }
  }

  val unwrapValue =
    mapKeyMeta.arguments
      .firstOrNull { it.name.asString() == "unwrapValue" }
      ?.let { (it.expression as? KaAnnotationValue.ConstantValue)?.value?.value } != false
  val keyType =
    if (unwrapValue) {
      val constructor =
        annotationClass.memberScope.constructors.firstOrNull { it.isPrimary } ?: return null
      constructor.valueParameters.firstOrNull()?.returnType ?: return null
    } else {
      annotationClass.defaultType
    }
  val snapshot = toKaAnnotationSnapshot(annotation) ?: return null
  return KaMapKey(
    keyType = typeIdentity(keyType),
    annotation = snapshot.resolveImplicitClassKey(mapKeyMeta, implicitClassId),
    unwrapValue = unwrapValue,
  )
}

private fun KaAnnotationSnapshot.resolveImplicitClassKey(
  mapKeyMeta: KaAnnotation,
  implicitClassId: ClassId?,
): KaAnnotationSnapshot {
  if (implicitClassId == null) return this

  if (!mapKeyMeta.booleanArgument("implicitClassKey")) {
    return this
  }

  val valueArgument = arguments.firstOrNull { it.first.asString() == "value" }
  val existingClassReference = valueArgument?.second as? KaAnnotationValueSnapshot.KClassRef
  val hasExplicitClassKey =
    valueArgument != null && existingClassReference?.classId != StandardClassIds.Nothing
  if (hasExplicitClassKey) return this

  val resolvedClassReference = KaAnnotationValueSnapshot.KClassRef(implicitClassId)
  val resolvedArguments =
    if (valueArgument == null) {
      arguments + (Name.identifier("value") to resolvedClassReference)
    } else {
      arguments.map { argument ->
        if (argument.first.asString() == "value") {
          argument.first to resolvedClassReference
        } else {
          argument
        }
      }
    }
  return copy(arguments = resolvedArguments)
}

/**
 * Computes the bindings originated by this declaration: `@Provides`/`@Binds`/`@Multibinds`
 * callables, injected classes, contributed bindings, and instance-binding factory parameters.
 * [onDeclarationFile] tracks files read for inherited member injection and generic bounds.
 */
internal fun KtDeclaration.bindingData(
  session: KaSession,
  options: MetroOptions,
  onDeclarationFile: ((PsiFile) -> Unit)? = null,
): List<BindingData> {
  return when (this) {
    is KtPropertyAccessor -> property.bindingData(session, options, onDeclarationFile)
    is KtNamedFunction,
    is KtProperty ->
      (this as KtCallableDeclaration).callableBindingData(session, options, onDeclarationFile)
    is KtParameter -> instanceBindingData(session, options)
    is KtClassOrObject -> classBindingData(session, options, onDeclarationFile)
    is KtConstructor<*> ->
      getContainingClassOrObject().classBindingData(session, options, onDeclarationFile)
    else -> emptyList()
  }
}

private fun KtCallableDeclaration.callableBindingData(
  session: KaSession,
  options: MetroOptions,
  onDeclarationFile: ((PsiFile) -> Unit)?,
): List<BindingData> =
  with(session) {
    val symbol = this@callableBindingData.symbol as? KaCallableSymbol ?: return@with emptyList()
    callableBindingView(symbol).bindingData(session, options, onDeclarationFile)
  }

/** Recover the source contribution from a generated library member's container. */
private fun KaSession.generatedElementId(
  symbol: KaCallableSymbol,
  options: MetroOptions,
  mapKey: KaMapKey?,
): String? {
  val owner = symbol.containingDeclaration as? KaClassSymbol ?: return null
  val contribution =
    owner.annotations.firstOrNull { it.classId == MetroClassIds.metroContribution } ?: return null
  val scope = annotationScopeKeys(contribution).singleOrNull() ?: return null
  val origin = owner.originClassId(options) ?: return null
  return generatedMultibindingElementId(origin, scope, mapKey?.annotationIdentity)
}

/** Computes callable binding data from declaration metadata and use-site-substituted types. */
internal fun CallableBindingView.bindingData(
  session: KaSession,
  options: MetroOptions,
  onDeclarationFile: ((PsiFile) -> Unit)?,
): List<BindingData> =
  with(session) {
    val callable = this@bindingData
    val symbol = callable.symbol
    val annotations = metroAnnotations(symbol, options, AnnotationSite.Callable)
    val qualifier = annotations.qualifier?.let { toKaAnnotationSnapshot(it) }
    val scope = annotations.scope?.let { toKaAnnotationSnapshot(it) }
    val returnType = callable.returnType
    val mapKeyInfo =
      if (annotations.isIntoMap) {
        annotations.mapKey?.let { mapKeyInfo(it, options) }
      } else {
        null
      }

    // Mirrors the compiler's transformIfIntoMultibinding: a contribution keeps its element key as
    // declared and joins its multibinding by id. Ids canonicalize through provider wrappers so `V`,
    // `Provider<V>`, and `() -> V` contributions join the same multibinding as any accessor
    // spelling.
    fun multibindingContribution(elementKey: KaTypeKey): MultibindingContribution? {
      val isIntoMap = annotations.isIntoMap
      val isElementsIntoSet = annotations.isElementsIntoSet
      val contributesCollection = isIntoMap || isElementsIntoSet
      if (!contributesCollection && !annotations.isIntoSet) {
        return null
      }

      val canonicalKey = contextualTypeKey(returnType, elementKey.qualifier, options).typeKey
      val bindingId =
        when {
          isIntoMap -> {
            val mapKeyType = mapKeyInfo?.keyType ?: return null
            createMapBindingId(mapKeyType, canonicalKey)
          }
          isElementsIntoSet -> {
            // `@ElementsIntoSet fun x(): Collection<X>` contributes X elements
            val elementType = canonicalKey.type.typeArguments.singleOrNull()?.type ?: return null
            canonicalKey.copy(type = elementType).computeMultibindingId()
          }
          else -> canonicalKey.computeMultibindingId()
        }

      val elementId = generatedElementId(symbol, options, mapKeyInfo) ?: callableElementId(symbol)
      if (elementId == null) {
        return null
      }

      return MultibindingContribution(bindingId, elementId)
    }

    when {
      annotations.isBinds -> {
        val source = callable.receiver ?: callable.valueParameters.singleOrNull()
        if (source == null) {
          if (callable.valueParameters.isNotEmpty()) {
            return@with emptyList()
          }

          // A parameterless @Binds explicitly provides the target through its own constructor.
          val target = returnType.fullyExpandedType as? KaClassType ?: return@with emptyList()
          val owner = target.symbol as? KaNamedClassSymbol ?: return@with emptyList()
          val constructor = findInjectConstructorSymbol(owner, options) ?: return@with emptyList()
          owner.psi?.containingFile?.let { onDeclarationFile?.invoke(it) }
          val inputs =
            injectConstructorDependencyKeys(owner, options, constructor, onDeclarationFile)
          val members = memberInjectDependencyKeys(owner, options, onDeclarationFile)

          return@with listOf(
            BindingData(
              typeKey(returnType, qualifier),
              BindingData.Kind.PROVIDED,
              scopeAnnotation(owner, options),
              owner.name.asString(),
              dependencies = inputs + members,
              memberInjectionOwnerIds = memberInjectOwnerClassIds(owner),
              isGraphPrivate = annotations.isGraphPrivate,
              isParameterlessBinds = true,
            ),
          )
        }

        // Alias inputs use this key directly and skip ordinary parameter extraction.
        val sourceType = source.returnType
        val sourceQualifier = qualifierAnnotation(source.symbol, options)
        val consumedKey = contextualTypeKey(sourceType, sourceQualifier, options, onDeclarationFile)
        val implementationName =
          (sourceType.fullyExpandedType as? KaClassType)?.classId?.shortClassName?.asString()
        val elementKey = typeKey(returnType, qualifier)
        val contribution = multibindingContribution(elementKey)
        listOf(
          BindingData(
            elementKey,
            BindingData.Kind.ALIAS,
            scope,
            implementationName,
            consumedKey,
            multibindingContribution = contribution,
            mapKey = mapKeyInfo,
            isGraphPrivate = annotations.isGraphPrivate,
            genericSignature =
              genericBindingSignature(
                symbol,
                elementKey,
                contribution?.bindingId,
                options,
                onDeclarationFile,
              ),
          ),
        )
      }
      annotations.isBindsOptionalOf -> {
        // `@BindsOptionalOf fun foo(): Foo` exposes `Optional<Foo>`, present when Foo is bound and
        // absent otherwise. Mirrors the compiler's IrBinding.CustomWrapper. Wrappers carry no
        // scope.
        val implementationName =
          (returnType.fullyExpandedType as? KaClassType)?.classId?.shortClassName?.asString()
        val wrappedContextKey =
          contextualTypeKey(returnType, qualifier, options, onDeclarationFile).withDefault(true)
        listOf(
          BindingData(
            optionalTypeKey(returnType, qualifier),
            BindingData.Kind.CUSTOM_WRAPPER,
            null,
            implementationName,
            dependencies = listOf(wrappedContextKey),
            isGraphPrivate = annotations.isGraphPrivate,
          ),
        )
      }
      annotations.isMultibinds -> {
        val multibinds = annotations.multibinds
        val explicitAllowEmpty =
          multibinds
            ?.arguments
            ?.firstOrNull { it.name.asString() == "allowEmpty" }
            ?.let { (it.expression as? KaAnnotationValue.ConstantValue)?.value?.value as? Boolean }
        val daggerDefault =
          options.enableDaggerRuntimeInterop && multibinds?.classId == DAGGER_MULTIBINDS

        listOf(
          BindingData(
            typeKey(returnType, qualifier),
            BindingData.Kind.MULTIBINDING,
            scope,
            null,
            allowEmpty = explicitAllowEmpty ?: daggerDefault,
            metroMultibindsAnnotation = sourceMetroMultibindsAnnotation(symbol, options),
            isGraphPrivate = annotations.isGraphPrivate,
          ),
        )
      }
      annotations.isProvides -> {
        val elementType =
          if (annotations.isElementsIntoSet) {
            val expanded = returnType.fullyExpandedType as? KaClassType ?: return@with emptyList()
            if (expanded.classId !in COLLECTION_LIKE_CLASS_IDS) return@with emptyList()
            expanded.typeArguments.firstOrNull()?.type ?: return@with emptyList()
          } else {
            returnType
          }
        val elementKey = typeKey(elementType, qualifier)
        val contribution = multibindingContribution(elementKey)
        // Extension receivers on provider callables are dependencies, same as value parameters.
        val receiverDependency =
          callable.receiver?.let {
            dependencyKey(it.returnType, it.symbol, options, onDeclarationFile)
          }
        val dependencies =
          listOfNotNull(receiverDependency) +
            callable.dependencyParameters
              .filterIndexed { index, parameter ->
                checkCanceledEvery(index)
                !parameter.symbol.hasAnyAnnotation(options.assistedAnnotations)
              }
              .map { dependencyKey(it.returnType, it.symbol, options, onDeclarationFile) }
        listOf(
          BindingData(
            elementKey,
            BindingData.Kind.PROVIDED,
            scope,
            null,
            multibindingContribution = contribution,
            dependencies = dependencies,
            isSuspend = (symbol as? KaNamedFunctionSymbol)?.isSuspend == true,
            mapKey = mapKeyInfo,
            isGraphPrivate = annotations.isGraphPrivate,
            genericSignature =
              genericBindingSignature(
                symbol,
                elementKey,
                contribution?.bindingId,
                options,
                onDeclarationFile,
              ),
          ),
        )
      }
      else -> emptyList()
    }
  }

/**
 * The type parameters of a provider, alias or contributed class. A generic [pattern] belongs in
 * derived lookup. Generic multibinding contributions stay ordinary bindings because FIR rejects
 * them.
 *
 * Each type parameter's identity comes from its occurrence in [pattern]. That keeps it equal to the
 * occurrences in dependency keys from the same declaration. Library declarations compiled with
 * derived bindings, so they're always enabled.
 */
private fun KaSession.genericBindingSignature(
  symbol: KaSymbol,
  pattern: KaTypeKey,
  multibindingId: String?,
  options: MetroOptions,
  onDeclarationFile: ((PsiFile) -> Unit)?,
): GenericBindingSignature? {
  if (multibindingId != null) {
    return null
  }

  val fallbackOwner: String
  val providerName: String
  val typeParameters =
    when (symbol) {
      is KaNamedFunctionSymbol -> {
        val parameters =
          symbol.typeParameters.ifEmpty {
            return null
          }

        val id = symbol.callableId
        fallbackOwner = id?.toString().orEmpty()
        providerName = id?.asSingleFqName()?.asString() ?: symbol.name.asString()
        parameters
      }

      is KaNamedClassSymbol -> {
        val parameters =
          symbol.typeParameters.ifEmpty {
            return null
          }

        val id = symbol.classId
        fallbackOwner = id?.asString().orEmpty()
        providerName = id?.asSingleFqName()?.asString() ?: symbol.name.asString()
        parameters
      }

      else -> return null
    }

  val patternParameters = typeParametersIn(pattern.type.identity)

  val parameters = typeParameters.mapIndexed { index, parameter ->
    checkCanceledEvery(index)
    val name = parameter.name.asString()
    val identity =
      patternParameters.firstOrNull { it.name == name }
        ?: TypeIdentity.TypeParameter(fallbackOwner, -1, name)

    // Bound checks read each bound's declared variances and its arguments' supertypes.
    val upperBounds =
      parameter.upperBounds.map {
        typeSnapshot(it, captureHierarchy = true, onDeclarationFile = onDeclarationFile)
      }
    GenericTypeParameter(name, identity, upperBounds)
  }

  val isLibrary =
    symbol.origin == KaSymbolOrigin.LIBRARY || symbol.origin == KaSymbolOrigin.JAVA_LIBRARY

  return GenericBindingSignature(
    parameters,
    providerName,
    options.enableDerivedBindings || isLibrary,
  )
}

/** Every type parameter in [type], in their non-null form and first-occurrence order. */
private fun typeParametersIn(type: TypeIdentity): Set<TypeIdentity.TypeParameter> {
  val result = linkedSetOf<TypeIdentity.TypeParameter>()

  fun collect(node: TypeIdentity) {
    when (node) {
      is TypeIdentity.TypeParameter -> result += node.copy(nullability = Nullability.NotNull)

      is TypeIdentity.Class ->
        for (argument in node.arguments) {
          if (argument is TypeArgumentIdentity.Projection) {
            collect(argument.type)
          }
        }

      is TypeIdentity.Flexible -> {
        collect(node.lower)
        collect(node.upper)
      }

      is TypeIdentity.Intersection -> node.types.forEach(::collect)
      is TypeIdentity.Unresolved -> {}
    }
  }

  collect(type)
  return result
}

private fun KtParameter.instanceBindingData(
  session: KaSession,
  options: MetroOptions,
): List<BindingData> =
  with(session) {
    val symbol =
      this@instanceBindingData.symbol as? KaValueParameterSymbol ?: return@with emptyList()
    CallableParameterView(symbol, symbol.returnType).instanceBindingData(this, options)
  }

private fun generatedContribution(
  elementKey: KaTypeKey,
  originClassId: ClassId?,
  scopes: Set<ClassId>,
  mapKey: KaMapKey?,
): MultibindingContribution? {
  val origin = originClassId ?: return null
  val scope = scopes.singleOrNull() ?: return null
  val bindingId =
    if (mapKey != null) {
      createMapBindingId(mapKey.keyType, elementKey)
    } else {
      elementKey.computeMultibindingId()
    }
  val elementId = generatedMultibindingElementId(origin, scope, mapKey?.annotationIdentity)
  return MultibindingContribution(bindingId, elementId)
}

/** The generated provider calls the function directly in both contribution modes. */
internal fun KaSession.functionContributionData(
  function: KtNamedFunction,
  symbol: KaNamedFunctionSymbol,
  wrapperId: ClassId,
  dependencies: List<KaContextualTypeKey>,
  qualifier: KaAnnotationSnapshot?,
  options: MetroOptions,
): List<BindingData> = buildList {
  fun isMapKey(annotation: KaAnnotation): Boolean {
    val id = annotation.classId ?: return false
    return findClass(id)?.hasAnyAnnotation(options.mapKeyAnnotations) == true
  }

  val returnType = symbol.returnType
  if ((returnType as? KaAnnotated)?.annotations?.any(::isMapKey) == true) {
    return@buildList
  }

  for ((index, annotation = value) in symbol.annotations.withIndex()) {
    checkCanceledEvery(index)
    if (annotation.classId !in options.functionContributionAnnotations) {
      continue
    }

    val isMap = annotation.classId == MetroClassIds.contributesIntoMap
    val explicit = explicitContributedBoundType(function, annotation)
    val boundType = explicit ?: returnType
    val annotatedType = boundType as? KaAnnotated
    val boundQualifier = contributionQualifier(annotation, annotatedType, qualifier, options)
    val elementType = unannotatedBoundType(boundType)
    val elementKey = typeKey(elementType, boundQualifier)
    val mapKey =
      if (isMap) {
        val annotations = symbol.annotations + (explicit as? KaAnnotated)?.annotations.orEmpty()

        // An implicit class key still counts toward the one-key limit.
        val key = annotations.singleOrNull(::isMapKey) ?: continue
        mapKeyInfo(key, options, requireExplicitClassKey = true) ?: continue
      } else {
        null
      }

    val canonicalKey = contextualTypeKey(elementType, boundQualifier, options).typeKey
    val scopes = annotationScopeKeys(annotation)
    val contribution = generatedContribution(canonicalKey, wrapperId, scopes, mapKey) ?: continue
    add(
      BindingData(
        key = elementKey,
        kind = BindingData.Kind.PROVIDED,
        scope = null,
        implementationName = function.name,
        multibindingContribution = contribution,
        originClassId = wrapperId,
        replaces = classListArgument(annotation, "replaces").toSet(),
        contributionScopes = scopes,
        priority = annotation.multibindingPriority(options, symbol.origin, isMap),
        dependencies = dependencies,
        isSuspend = symbol.isSuspend,
        mapKey = mapKey,
        isClassContribution = true,
      ),
    )
  }
}

private fun KtClassOrObject.classBindingData(
  session: KaSession,
  options: MetroOptions,
  onDeclarationFile: ((PsiFile) -> Unit)?,
): List<BindingData> =
  with(session) {
    val ktClass = this@classBindingData
    val classSymbol = ktClass.symbol as? KaNamedClassSymbol ?: return@with emptyList()
    val result = mutableListOf<BindingData>()
    val qualifier = qualifierAnnotation(classSymbol, options)
    val scope = scopeAnnotation(classSymbol, options)
    val originClassId = ktClass.getClassId()
    val injectConstructor = findInjectConstructorSymbol(classSymbol, options)
    val hasPrivateInjectConstructor =
      (injectConstructor?.psi as? KtConstructor<*>)?.hasModifier(KtTokens.PRIVATE_KEYWORD) == true

    val contributionIds = options.contributesBindingLikeAnnotations
    val usesContributionProvider =
      when {
        !options.generateContributionProviders -> false
        classSymbol.origin == KaSymbolOrigin.LIBRARY -> false
        hasPrivateInjectConstructor -> false
        classSymbol.hasAnyAnnotation(options.contributionProviderExclusionAnnotations) -> false
        else -> classSymbol.hasAnyAnnotation(contributionIds)
      }

    val ownsInjectBinding = injectConstructor != null && !usesContributionProvider
    val constructorDependencies =
      injectConstructorDependencyKeys(classSymbol, options, injectConstructor, onDeclarationFile)
    val memberInjectionOwnerIds =
      if (ownsInjectBinding) {
        memberInjectOwnerClassIds(classSymbol)
      } else {
        emptySet()
      }

    if (ownsInjectBinding) {
      val isAssisted =
        classSymbol.hasAnyAnnotation(options.assistedInjectAnnotations) ||
          injectConstructor.hasAnyAnnotation(options.assistedInjectAnnotations)
      result +=
        BindingData(
          typeKey(classSymbol.defaultType, qualifier),
          BindingData.Kind.CONSTRUCTOR_INJECTED,
          scope,
          ktClass.name,
          originClassId = originClassId,
          constructorDependencies = constructorDependencies,
          memberDependencies = memberInjectDependencyKeys(classSymbol, options, onDeclarationFile),
          memberInjectionOwnerIds = memberInjectionOwnerIds,
          isAssisted = isAssisted,
        )
    }

    // Normal contributions alias the implementation. Generated contribution providers call its
    // constructor directly, so they neither expose its own type nor perform member injection.
    val consumedKey =
      if (ownsInjectBinding || classSymbol.hasAnyAnnotation(options.assistedFactoryAnnotations)) {
        contextualTypeKey(classSymbol.defaultType, qualifier, options)
      } else {
        null
      }

    val intoSetIds =
      options.contributesIntoSetAnnotations + options.customContributesIntoSetAnnotations
    for ((index, annotation = value) in classSymbol.annotations.withIndex()) {
      checkCanceledEvery(index)
      val classId = annotation.classId ?: continue
      if (classId !in contributionIds) {
        continue
      }

      val boundType = contributedBoundType(ktClass, classSymbol, annotation) ?: continue
      val annotatedBoundType = boundType as? KaAnnotated
      val boundQualifier = contributionQualifier(annotation, annotatedBoundType, qualifier, options)
      val elementType = unannotatedBoundType(boundType)
      val elementKey = typeKey(elementType, boundQualifier)
      val contributionScopes = annotationScopeKeys(annotation)
      val replaces = classListArgument(annotation, "replaces").toSet()
      val bindingKind =
        if (usesContributionProvider) BindingData.Kind.PROVIDED else BindingData.Kind.ALIAS
      val providerDependencies =
        if (usesContributionProvider) constructorDependencies else emptyList()
      val isBindingAnnotation = classId in options.contributesBindingAnnotations
      val isMultibindingBindingContribution =
        isBindingAnnotation && annotation.isMultibindingContribution()
      val isCustomSetContribution = classId in options.customContributesIntoSetAnnotations
      val isMapAnnotation = classId in options.contributesIntoMapAnnotations
      val classMapKeyInfo =
        if (isCustomSetContribution || isMapAnnotation) {
          mapKeyInfo(classSymbol, options, originClassId)
        } else {
          null
        }
      val contributionMapKeyInfo =
        if (isMapAnnotation) {
          val typeMapKeyInfo = annotatedBoundType?.let { mapKeyInfo(it, options, originClassId) }
          typeMapKeyInfo ?: classMapKeyInfo
        } else {
          classMapKeyInfo
        }
      val isMapContribution = isMapAnnotation || contributionMapKeyInfo != null
      val isSetContribution = classId in intoSetIds || isMultibindingBindingContribution

      when {
        isBindingAnnotation && !isMultibindingBindingContribution -> {
          val signature =
            genericBindingSignature(classSymbol, elementKey, null, options, onDeclarationFile)
          if (signature?.isEnabled == false) {
            continue
          }

          result +=
            BindingData(
              key = elementKey,
              kind = bindingKind,
              scope = scope,
              implementationName = ktClass.name,
              consumedKey = consumedKey,
              originClassId = originClassId,
              replaces = replaces,
              contributionScopes = contributionScopes,
              priority = annotation.priority(options, classSymbol.origin),
              dependencies = providerDependencies,
              memberInjectionOwnerIds = memberInjectionOwnerIds,
              isClassContribution = true,
              genericSignature = signature,
            )
        }

        isMapContribution || isSetContribution -> {
          if (isMapContribution && contributionMapKeyInfo == null) {
            continue
          }

          val contribution =
            generatedContribution(
              elementKey,
              originClassId,
              contributionScopes,
              contributionMapKeyInfo,
            ) ?: continue
          val priority =
            annotation.multibindingPriority(options, classSymbol.origin, isMapContribution)

          result +=
            BindingData(
              key = elementKey,
              kind = bindingKind,
              scope = scope,
              implementationName = ktClass.name,
              consumedKey = consumedKey,
              multibindingContribution = contribution,
              originClassId = originClassId,
              replaces = replaces,
              contributionScopes = contributionScopes,
              priority = priority,
              dependencies = providerDependencies,
              memberInjectionOwnerIds = memberInjectionOwnerIds,
              mapKey = contributionMapKeyInfo,
              isClassContribution = true,
            )
        }
      }
    }
    result
  }

/**
 * Determines the bound type of a `@ContributesBinding`-style annotation: an explicit `binding<T>()`
 * (or Anvil-interop `boundType`) argument when present, otherwise the sole non-`Any` supertype.
 * Mirrors the compiler's `resolvedBindingArgument`.
 */
private fun KaSession.contributedBoundType(
  ktClass: KtClassOrObject,
  classSymbol: KaNamedClassSymbol,
  annotation: KaAnnotation,
): KaType? {
  explicitContributedBoundType(ktClass, annotation)?.let {
    return it
  }
  return when (val resolution = implicitContributedBoundType(classSymbol)) {
    is BoundTypeResolution.Resolved -> resolution.type
    else -> null
  }
}

private fun KaSession.explicitContributedBoundType(
  declaration: KtDeclaration,
  annotation: KaAnnotation,
): KaType? {
  // Anvil interop: boundType is a KClass argument, available structurally even from binaries
  val anvilBoundType =
    annotation.arguments
      .firstOrNull { it.name.asString() == "boundType" }
      ?.let { (it.expression as? KaAnnotationValue.ClassLiteralValue)?.type }
  if (anvilBoundType != null) return anvilBoundType

  // Metro's binding<T>() carries the bound type as a *type argument* of a nested annotation,
  // which the Analysis API doesn't expose structurally, so read it from PSI. For binary classes
  // KaAnnotation.psi is null, but the decompiled class renders its annotation entries.
  val entryPsi =
    annotation.psi as? KtAnnotationEntry
      ?: declaration.annotationEntries.firstOrNull {
        it.shortName == annotation.classId?.shortClassName
      }
  val explicitTypeRef =
    entryPsi?.valueArguments?.firstNotNullOfOrNull { argument ->
      val call = argument.getArgumentExpression() as? KtCallExpression
      if (call?.calleeExpression?.text == "binding") {
        call.typeArguments.firstOrNull()?.typeReference
      } else {
        null
      }
    }
  return explicitTypeRef?.type
}

/** Keeps contribution indexing and source actions on the same implicit bound-type decision. */
internal fun KaSession.implicitContributedBoundType(
  classSymbol: KaNamedClassSymbol,
): BoundTypeResolution<KaType> {
  // The implicit bound type comes from a supertype's @DefaultBinding or the sole supertype.
  // The shared decision preserves ambiguous choices for the caller to handle.
  val superTypes =
    classSymbol.superTypes.filterIndexed { index, type ->
      checkCanceledEvery(index)
      !type.isAnyType
    }
  return resolveImplicitBoundType(superTypes) { superType ->
    val supertypeSymbol = (superType.fullyExpandedType as? KaClassType)?.symbol as? KaClassSymbol
    supertypeSymbol?.let { resolveDefaultBindingType(it) }
  }
}

/** Retains an edit target only when the declaration has one resolved Metro source annotation. */
private fun sourceMetroMultibindsAnnotation(
  symbol: KaCallableSymbol,
  options: MetroOptions,
): SmartPsiElementPointer<KtAnnotationEntry>? {
  val annotations = buildList {
    symbol.forEachBindingAnnotation {
      if (it.classId in options.multibindsAnnotations) {
        add(it)
      }
    }
  }

  val annotation = annotations.distinctBy { it.psi ?: it }.singleOrNull() ?: return null
  if (annotation.classId != MetroClassIds.multibinds) return null
  val entry = annotation.psi as? KtAnnotationEntry ?: return null
  val file = entry.containingFile as? KtFile ?: return null
  if (file.isCompiled) return null
  val virtualFile = file.virtualFile ?: return null
  if (!ProjectFileIndex.getInstance(entry.project).isInSourceContent(virtualFile)) return null
  return SmartPointerManager.createPointer(entry)
}

/** Removes outer type annotations without replacing the declared projections or nullability. */
private fun KaSession.unannotatedBoundType(boundType: KaType): KaType {
  val annotatedType = boundType as? KaAnnotated ?: return boundType
  if (annotatedType.annotations.isEmpty()) return boundType

  val classType = boundType.fullyExpandedType as? KaClassType ?: return boundType
  return buildClassType(classType.classId) {
    isMarkedNullable = classType.isMarkedNullable
    for ((index, projection = value) in classType.typeArguments.withIndex()) {
      checkCanceledEvery(index)
      argument(projection)
    }
  }
}

/**
 * Resolves a supertype's `@DefaultBinding<T>` type argument: from source PSI when available, or
 * from the generated `DefaultBindingMirror.defaultBinding()` return type for binaries (annotation
 * type arguments don't survive into metadata).
 */
private fun KaSession.resolveDefaultBindingType(supertypeSymbol: KaClassSymbol): KaType? {
  val annotation =
    supertypeSymbol.annotations.firstOrNull { it.classId == MetroClassIds.defaultBinding }
      ?: return null
  (annotation.psi as? KtAnnotationEntry)?.typeArguments?.firstOrNull()?.typeReference?.let {
    return it.type
  }
  val mirror =
    supertypeSymbol.declaredMemberScope.classifiers
      .withIndex()
      .onEach { checkCanceledEvery(it.index) }
      .map { it.value }
      .filterIsInstance<KaNamedClassSymbol>()
      .firstOrNull { it.name.asString() == "DefaultBindingMirror" } ?: return null
  return mirror.declaredMemberScope.callables
    .withIndex()
    .onEach { checkCanceledEvery(it.index) }
    .map { it.value }
    .filterIsInstance<KaNamedFunctionSymbol>()
    .firstOrNull { it.name.asString() == "defaultBinding" }
    ?.returnType
}

/**
 * Resolves the constructor Metro injects for [classSymbol]. Works for both source and library
 * classes.
 */
internal fun KaSession.findInjectConstructorSymbol(
  classSymbol: KaNamedClassSymbol,
  options: MetroOptions,
): KaConstructorSymbol? {
  if (!classSymbol.isInjectableKind()) return null
  val classLevel = hasClassLevelInject(classSymbol, options)
  val constructors = classSymbol.memberScope.constructors.toList()
  val annotatedConstructor =
    constructors.withIndex().firstNotNullOfOrNull { (index, constructor = value) ->
      checkCanceledEvery(index)
      constructor.takeIf { it.hasAnyAnnotation(options.allInjectAnnotations) }
    }
  if (annotatedConstructor != null) return annotatedConstructor
  return if (classLevel) constructors.firstOrNull { it.isPrimary } else null
}

/**
 * The dependency keys of [classSymbol]'s inject constructor. `@Assisted` parameters are excluded
 * because they are supplied at creation time, not by the graph.
 */
internal fun KaSession.injectConstructorDependencyKeys(
  classSymbol: KaNamedClassSymbol,
  options: MetroOptions,
  constructor: KaConstructorSymbol? = findInjectConstructorSymbol(classSymbol, options),
  onDeclarationFile: ((PsiFile) -> Unit)? = null,
): List<KaContextualTypeKey> {
  return constructor
    ?.valueParameters
    .orEmpty()
    .filterIndexed { index, parameter ->
      checkCanceledEvery(index)
      !parameter.hasAnyAnnotation(options.assistedAnnotations)
    }
    .map { dependencyKey(it, options, onDeclarationFile) }
}

/**
 * Builds one assisted-factory binding without following its factory-typed dependencies. The factory
 * constructs its target directly, so dependencies use the concrete requested type arguments rather
 * than the target class's unspecialized default type.
 */
internal fun KaSession.assistedFactoryBinding(
  classSymbol: KaNamedClassSymbol,
  factoryType: KaClassType,
  options: MetroOptions,
  pointerManager: SmartPointerManager,
  factoryKey: KaTypeKey = typeKey(factoryType, qualifierAnnotation(classSymbol, options)),
  onDependencyType: ((KaType) -> Unit)? = null,
  onDeclarationFile: ((PsiFile) -> Unit)? = null,
): KaBinding.AssistedFactory? {
  val declaration = classSymbol.psi ?: return null
  declaration.containingFile?.let { onDeclarationFile?.invoke(it) }
  val factoryFunction = assistedFactoryFunction(factoryType)
  val samFunction = factoryFunction?.symbol as? KaNamedFunctionSymbol
  samFunction?.psi?.containingFile?.let { onDeclarationFile?.invoke(it) }
  val targetType = factoryFunction?.returnType?.fullyExpandedType as? KaClassType
  val targetSymbol = targetType?.symbol as? KaNamedClassSymbol
  targetSymbol?.psi?.containingFile?.let { onDeclarationFile?.invoke(it) }
  return KaBinding.AssistedFactory(
    pointerManager.createSmartPsiElementPointer(declaration),
    factoryKey,
    scopeAnnotation(classSymbol, options),
    targetSymbol?.classId?.shortClassName?.asString(),
    targetType?.let { typeKey(it, qualifier = null) },
    originClassId = classSymbol.classId,
    targetConstructorDependencies =
      targetType
        ?.let { injectConstructorDependencyKeys(it, options, onDeclarationFile, onDependencyType) }
        .orEmpty(),
    targetMemberDependencies =
      targetType
        ?.let { memberInjectDependencyKeys(it, options, onDeclarationFile, onDependencyType) }
        .orEmpty(),
    memberInjectionOwnerIds = targetSymbol?.let { memberInjectOwnerClassIds(it) }.orEmpty(),
    factoryFunctionName = samFunction?.name?.asString(),
    factoryFunctionIsSuspend = samFunction?.isSuspend == true,
  )
}

/** Resolves constructor dependencies with the concrete arguments of an assisted factory target. */
@OptIn(KaExperimentalApi::class)
internal fun KaSession.injectConstructorDependencyKeys(
  classType: KaClassType,
  options: MetroOptions,
  onDeclarationFile: ((PsiFile) -> Unit)? = null,
  onDependencyType: ((KaType) -> Unit)? = null,
): List<KaContextualTypeKey> {
  val classSymbol = classType.symbol as? KaNamedClassSymbol ?: return emptyList()
  val constructor = findInjectConstructorSymbol(classSymbol, options) ?: return emptyList()
  val typeParameters = classSymbol.typeParameters
  if (typeParameters.isEmpty() && onDependencyType == null) {
    return injectConstructorDependencyKeys(classSymbol, options, constructor, onDeclarationFile)
  }

  val substitutions = typeParameters.mapIndexedNotNull { index, parameter ->
    checkCanceledEvery(index)
    val argument = classType.typeArguments.getOrNull(index)?.type ?: return@mapIndexedNotNull null
    parameter to argument
  }
  if (substitutions.isEmpty() && onDependencyType == null) {
    return injectConstructorDependencyKeys(classSymbol, options, constructor, onDeclarationFile)
  }

  val substitutor = if (substitutions.isEmpty()) null else createSubstitutor(substitutions.toMap())
  return constructor.valueParameters
    .filterIndexed { index, parameter ->
      checkCanceledEvery(index)
      !parameter.hasAnyAnnotation(options.assistedAnnotations)
    }
    .map { parameter ->
      val dependencyType = substitutor?.substitute(parameter.returnType) ?: parameter.returnType
      onDependencyType?.invoke(dependencyType)
      dependencyKey(dependencyType, parameter, options, onDeclarationFile)
    }
}

/**
 * The dependency keys of [classSymbol]'s member injection sites. Superclasses are only checked when
 * annotated with `@HasMemberInjections`, which Metro requires for inherited member injections.
 */
internal class MemberInjectSite(
  val ownerClassId: ClassId?,
  val declaration: KtElement?,
  val key: KaContextualTypeKey,
)

internal fun KaSession.memberInjectDependencyKeys(
  classSymbol: KaNamedClassSymbol,
  options: MetroOptions,
  onDeclarationFile: ((PsiFile) -> Unit)? = null,
): List<KaContextualTypeKey> {
  val owners = memberInjectOwners(classSymbol, onDeclarationFile)
  return declaredMemberInjectSites(owners, options, onDeclarationFile).map { it.key }
}

/** Resolves direct and inherited member injections through the target's specialized type scope. */
internal fun KaSession.memberInjectDependencyKeys(
  classType: KaClassType,
  options: MetroOptions,
  onDeclarationFile: ((PsiFile) -> Unit)? = null,
  onDependencyType: ((KaType) -> Unit)? = null,
): List<KaContextualTypeKey> {
  return memberInjectSites(classType, options, onDeclarationFile, onDependencyType).map { it.key }
}

/** Preserves member source locations while specializing direct and inherited injection sites. */
internal fun KaSession.memberInjectSites(
  classType: KaClassType,
  options: MetroOptions,
  onDeclarationFile: ((PsiFile) -> Unit)? = null,
  onDependencyType: ((KaType) -> Unit)? = null,
): List<MemberInjectSite> {
  val classSymbol = classType.symbol as? KaNamedClassSymbol ?: return emptyList()
  val owners = memberInjectOwners(classSymbol, onDeclarationFile)
  val hasNoTypeArguments = classSymbol.typeParameters.isEmpty() && classType.typeArguments.isEmpty()
  val useDeclaredMembers = owners.size == 1 && onDependencyType == null
  if (hasNoTypeArguments && useDeclaredMembers) {
    return declaredMemberInjectSites(owners, options, onDeclarationFile)
  }

  val scope =
    classType.scope ?: return declaredMemberInjectSites(owners, options, onDeclarationFile)
  val ownerIds = owners.mapNotNullTo(linkedSetOf()) { it.classId }
  val result = mutableListOf<MemberInjectSite>()
  for ((index, signature = value) in scope.getCallableSignatures().withIndex()) {
    checkCanceledEvery(index)
    val view = callableBindingView(signature) ?: continue
    val symbol = view.symbol
    val ownerId = symbol.callableId?.classId ?: continue
    if (ownerId !in ownerIds) continue
    when (symbol) {
      is KaPropertySymbol -> {
        val injectIds = options.allInjectAnnotations
        val injected =
          symbol.hasAnyAnnotation(injectIds) ||
            symbol.backingFieldSymbol?.hasAnyAnnotation(injectIds) == true ||
            symbol.setter?.hasAnyAnnotation(injectIds) == true
        if (injected) {
          onDependencyType?.invoke(view.returnType)
          result +=
            MemberInjectSite(
              ownerId,
              symbol.psi as? KtElement,
              dependencyKey(view.returnType, symbol, options, onDeclarationFile),
            )
        }
      }
      is KaNamedFunctionSymbol -> {
        if (symbol.hasAnyAnnotation(options.allInjectAnnotations)) {
          view.valueParameters.withIndex().mapTo(result) { (index, parameter = value) ->
            checkCanceledEvery(index)
            onDependencyType?.invoke(parameter.returnType)
            MemberInjectSite(
              ownerId,
              parameter.symbol.psi as? KtElement ?: symbol.psi as? KtElement,
              dependencyKey(parameter.returnType, parameter.symbol, options, onDeclarationFile),
            )
          }
        }
      }
      else -> {}
    }
  }
  return result
}

/** Reuse the owners found while checking inheritance when no specialized scope is needed. */
private fun KaSession.declaredMemberInjectSites(
  owners: List<KaNamedClassSymbol>,
  options: MetroOptions,
  onDeclarationFile: ((PsiFile) -> Unit)?,
): List<MemberInjectSite> {
  val result = mutableListOf<MemberInjectSite>()
  for ((index, owner = value) in owners.withIndex()) {
    checkCanceledEvery(index)
    collectDeclaredMemberInjectKeys(owner, options, result, onDeclarationFile)
  }
  return result
}

/** Classes whose declared injected members are included when [classSymbol] is injected. */
internal fun KaSession.memberInjectOwnerClassIds(classSymbol: KaNamedClassSymbol): Set<ClassId> {
  return memberInjectOwners(classSymbol).mapNotNullTo(linkedSetOf()) { it.classId }
}

/**
 * Reports files whose members or inheritance marker are read. The first unmarked superclass is a
 * dependency too, because adding its marker changes the inherited injection sites.
 */
internal fun KaSession.memberInjectOwners(
  classSymbol: KaNamedClassSymbol,
  onDeclarationFile: ((PsiFile) -> Unit)? = null,
): List<KaNamedClassSymbol> {
  val result = mutableListOf<KaNamedClassSymbol>()
  var current: KaNamedClassSymbol? = classSymbol
  var depth = 0
  if (onDeclarationFile != null) {
    classSymbol.psi?.containingFile?.let(onDeclarationFile)
  }
  while (current != null) {
    checkCanceledEvery(depth++)
    result += current
    val superclass = superClassSymbol(current) ?: break
    if (onDeclarationFile != null) {
      superclass.psi?.containingFile?.let(onDeclarationFile)
    }
    if (!superclass.hasAnyAnnotation(setOf(MetroClassIds.hasMemberInjections))) break
    current = superclass
  }
  return result
}

private fun KaSession.collectDeclaredMemberInjectKeys(
  classSymbol: KaNamedClassSymbol,
  options: MetroOptions,
  result: MutableList<MemberInjectSite>,
  onDeclarationFile: ((PsiFile) -> Unit)?,
) {
  val injectIds = options.allInjectAnnotations
  for ((index, callable = value) in classSymbol.declaredMemberScope.callables.withIndex()) {
    checkCanceledEvery(index)
    when (callable) {
      is KaPropertySymbol -> {
        // @Inject has no PROPERTY target. A bare annotation lands on the backing field.
        val injected =
          callable.hasAnyAnnotation(injectIds) ||
            callable.backingFieldSymbol?.hasAnyAnnotation(injectIds) == true ||
            callable.setter?.hasAnyAnnotation(injectIds) == true
        if (injected) {
          result +=
            MemberInjectSite(
              classSymbol.classId,
              callable.psi as? KtElement,
              dependencyKey(callable, options, onDeclarationFile),
            )
        }
      }
      is KaNamedFunctionSymbol ->
        if (callable.hasAnyAnnotation(injectIds)) {
          callable.valueParameters.withIndex().mapTo(result) { (index, parameter = value) ->
            checkCanceledEvery(index)
            MemberInjectSite(
              classSymbol.classId,
              parameter.psi as? KtElement ?: callable.psi as? KtElement,
              dependencyKey(parameter, options, onDeclarationFile),
            )
          }
        }
      else -> {}
    }
  }
}

private fun KaSession.superClassSymbol(classSymbol: KaNamedClassSymbol): KaNamedClassSymbol? {
  for ((index, superType = value) in classSymbol.superTypes.withIndex()) {
    checkCanceledEvery(index)
    val symbol =
      (superType.fullyExpandedType as? KaClassType)?.symbol as? KaNamedClassSymbol ?: continue
    if (symbol.classKind == KaClassKind.CLASS) return symbol
  }
  return null
}

/** Class-literal list argument values, such as `excludes`, `replaces`, and `bindingContainers`. */
internal fun classListArgument(annotation: KaAnnotation, name: String): List<ClassId> {
  val argument =
    annotation.arguments.firstOrNull { it.name.asString() == name } ?: return emptyList()
  return when (val value = argument.expression) {
    is KaAnnotationValue.ArrayValue ->
      value.values.mapIndexedNotNull { index, annotationValue ->
        checkCanceledEvery(index)
        classLiteralClassId(annotationValue)
      }
    else -> listOfNotNull(classLiteralClassId(value))
  }
}
