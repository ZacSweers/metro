// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.MetroAnnotations
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.exitProcessing
import dev.zacsweers.metro.compiler.graph.computeMultibindingId
import dev.zacsweers.metro.compiler.graph.createMapBindingId
import dev.zacsweers.metro.compiler.graph.generatedMultibindingElementId
import dev.zacsweers.metro.compiler.graph.identity.AnnotationValueIdentity
import dev.zacsweers.metro.compiler.graph.identity.ConstantKind
import dev.zacsweers.metro.compiler.graph.multibindingElementId
import dev.zacsweers.metro.compiler.ir.graph.IrBinding
import dev.zacsweers.metro.compiler.reportCompilerBug
import org.jetbrains.kotlin.builtins.StandardNames
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.builders.irString
import org.jetbrains.kotlin.ir.declarations.IrOverridableDeclaration
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.removeAnnotations
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.name.StandardClassIds

/**
 * [declaration] owns the annotations and determines the collection order. [sourceFunction] restores
 * the contributor's declaration when [declaration] is a mirror.
 */
context(context: IrMetroContext)
internal fun IrTypeKey.transformIfIntoMultibinding(
  annotations: MetroAnnotations<IrAnnotation>,
  declaration: IrSimpleFunction,
  sourceFunction: IrSimpleFunction = declaration,
): IrTypeKey {
  if (!annotations.isIntoMultibinding) {
    return this
  }

  // A compiled declaration's map key can be missing from the consumer's classpath. Check only
  // after merging all sites because the key and @IntoMap can be on different parts of a property.
  val mapKey = annotations.mapKey
  if (annotations.isIntoMap && mapKey == null) {
    context.reportCompat(
      declaration.correspondingPropertySymbol?.owner ?: declaration,
      context.metroDiagnostics.METRO_ERROR,
      "Found an @IntoMap annotation without any @MapKey annotations. " +
        "This may happen if this is an external declaration that has a map " +
        "key annotation that is not visible to this compilation. " +
        "Please check the original source.",
    )
    exitProcessing()
  }

  val source = sourceFunction.correspondingPropertySymbol?.owner ?: sourceFunction
  val callableId = declaration.callableElementId()
  val generatedId = source.generatedElementId(mapKey)
  val elementId =
    when {
      generatedId != null -> generatedId
      source is IrProperty -> source.callableElementId(usePropertyName = true)
      source === declaration -> callableId
      else -> source.callableElementId()
    }

  // Compute bindingId and multibindingTypeKey based on the annotation type
  val bindingId =
    if (mapKey != null) {
      val mapKeyTypeIr = mapKeyType(mapKey)
      createMapBindingId(mapKeyTypeIr, this)
    } else {
      val elementTypeKey =
        if (annotations.isElementsIntoSet) {
          val elementType = type.requireSimpleType().arguments.first().typeOrFail
          copy(type = elementType)
        } else {
          this
        }
      elementTypeKey.computeMultibindingId()
    }

  val qualifier = multibindingQualifier(declaration, bindingId, elementId)

  // Keep the old qualifier for ordering only when the source ID changed.
  val orderQualifier =
    if (elementId == callableId) {
      null
    } else {
      val identity = qualifier.identity
      val orderId = AnnotationValueIdentity.Constant(ConstantKind.String, callableId)
      identity.copy(arguments = listOf(identity.arguments.first(), orderId)).encoded
    }

  return copy(
    qualifier = qualifier,
    multibindingKeyData =
      IrTypeKey.MultibindingKeyData(
        this,
        mapKey,
        annotations.isElementsIntoSet,
        orderQualifier,
      ),
  )
}

/** Two receivers can contribute the same type to a collection through the same declaration. */
context(_: IrMetroContext)
internal fun IrTypeKey.remapContainerBinding(
  remapper: TypeRemapper,
  declaration: IrSimpleFunction,
): IrTypeKey {
  val key = remapTypes(remapper)
  val data = multibindingKeyData ?: return key
  val receiver = declaration.dispatchReceiverParameter?.type ?: return key
  val appliedReceiver = remapper.remapType(receiver)
  if (appliedReceiver == receiver) {
    return key
  }

  // Preserve the collection ID and the declaration's position among other contributors.
  val bindingId = checkNotNull(multibindingBindingId)
  val receiverId = appliedReceiver.typeIdentity().encoded
  val elementId = "${checkNotNull(multibindingBindingElementId)}|$receiverId"
  val orderQualifier = data.orderQualifier ?: checkNotNull(qualifier).identity.encoded

  return key.copy(
    qualifier = multibindingQualifier(declaration, bindingId, elementId),
    multibindingKeyData = data.copy(orderQualifier = orderQualifier),
  )
}

/** Each element has a distinct key within the collection identified by [bindingId]. */
context(context: IrMetroContext)
private fun multibindingQualifier(
  declaration: IrSimpleFunction,
  bindingId: String,
  elementId: String,
): IrAnnotation {
  val annotation =
    buildAnnotation(declaration.symbol, context.metroSymbols.multibindingElement) {
      it.arguments[0] = irString(bindingId)
      it.arguments[1] = irString(elementId)
    }

  return IrAnnotation(annotation)
}

/** Generated aliases and providers carry their origin and scope on the enclosing container. */
context(context: IrMetroContext)
private fun IrOverridableDeclaration<*>.generatedElementId(mapKey: IrAnnotation?): String? {
  val holder = parentClassOrNull ?: return null
  val marker = holder.getAnnotation(MetroIds.FqNames.MetroContribution) ?: return null
  val scope = marker.scopeOrNull() ?: return null
  val origin = holder.originClassId() ?: return null

  return generatedMultibindingElementId(origin, scope, mapKey?.identity)
}

/** The original getter name is needed only for the compiler's collection order. */
private fun IrOverridableDeclaration<*>.callableElementId(
  usePropertyName: Boolean = false,
): String {
  val function =
    when (this) {
      is IrProperty -> getter
      is IrSimpleFunction -> this
    }

  // Including the dispatch receiver added for Kotlin metadata would change the callable ID
  // and reorder existing multibindings.
  val parameters =
    if (function?.origin == Origins.MetroContributionCallableDeclaration) {
      function.regularParameters
    } else {
      function?.parameters.orEmpty()
    }

  return multibindingElementId(
    owner = parent.kotlinFqName,
    name = name,
    isSuspend = function?.isSuspend == true,
    parameterTypes = parameters.map { it.type.typeIdentity() },
    returnType = function?.returnType?.typeIdentity(),
    callableName =
      if (usePropertyName) {
        name
      } else {
        function?.name ?: name
      },
    isProperty = usePropertyName,
  )
}

internal fun createMapBindingId(mapKey: IrType, elementTypeKey: IrTypeKey): String {
  return createMapBindingId(mapKey.typeIdentity(), elementTypeKey)
}

context(context: IrMetroContext)
internal fun shouldUnwrapMapKeyValues(mapKey: IrAnnotation): Boolean {
  return shouldUnwrapMapKeyValues(mapKey.ir)
}

context(context: IrMetroContext)
internal fun shouldUnwrapMapKeyValues(mapKey: IrConstructorCall): Boolean {
  val mapKeyMapKeyAnnotation = mapKey.annotationClass.explicitMapKeyAnnotation()!!.ir
  val unwrapValue = mapKeyMapKeyAnnotation.getSingleConstBooleanArgumentOrNull() != false
  return unwrapValue
}

/**
 * Checks if the given map key annotation's `@MapKey` meta-annotation has `implicitClassKey = true`.
 */
context(context: IrMetroContext)
internal fun hasImplicitClassKey(mapKey: IrConstructorCall): Boolean {
  val mapKeyMapKeyAnnotation = mapKey.annotationClass.explicitMapKeyAnnotation()?.ir ?: return false
  return mapKeyMapKeyAnnotation.getConstBooleanArgumentOrNull(MetroIds.Names.implicitClassKey) ==
    true
}

/**
 * Checks if the given map key annotation's value is the `Nothing::class` sentinel, indicating it
 * should use the implicit class key.
 */
context(context: IrMetroContext)
internal fun isImplicitClassKeySentinel(mapKey: IrConstructorCall): Boolean {
  if (!hasImplicitClassKey(mapKey)) return false
  val classRef =
    mapKey.classReferenceArgument(StandardNames.DEFAULT_VALUE_PARAMETER, fallbackIndex = 0)
      ?: return true // No value → use implicit
  return classRef.classType.classOrNull?.owner?.classId == StandardClassIds.Nothing
}

/**
 * Populates an implicit class key annotation's value argument with a class reference to the given
 * [implicitType]. This replaces the `Nothing::class` sentinel with the actual class reference.
 */
context(context: IrMetroContext)
internal fun populateImplicitClassKey(mapKey: IrConstructorCall, implicitType: IrType) {
  val kClassType = context.irBuiltIns.kClassClass.typeWith(implicitType)
  mapKey.arguments[0] =
    IrClassReferenceImpl(
      startOffset = UNDEFINED_OFFSET,
      endOffset = UNDEFINED_OFFSET,
      type = kClassType,
      symbol = implicitType.classOrNull ?: return,
      classType = implicitType,
    )
}

/**
 * Returns a new [MetroAnnotations] whose [MetroAnnotations.mapKey] has its implicit class key
 * populated with a reference to [implicitType]. Returns `this` if there is no map key or the map
 * key is not using the implicit class key sentinel.
 */
context(context: IrMetroContext)
internal fun MetroAnnotations<IrAnnotation>.withPopulatedImplicitClassKey(
  implicitType: IrType,
): MetroAnnotations<IrAnnotation> {
  val mapKey = this.mapKey ?: return this
  if (!isImplicitClassKeySentinel(mapKey.ir)) return this
  val copied = mapKey.ir.deepCopyWithSymbols()
  populateImplicitClassKey(copied, implicitType)
  return copy(mapKey = IrAnnotation(copied))
}

/**
 * Resolves the implicit class type for a binding with an implicit class key. For injected class
 * bindings, this is the class itself. For provided/binds bindings, this is the input parameter type
 * (which should already be populated during contribution code gen for contributions). Validation
 * and map generation must resolve the same class.
 *
 * [binding] must be the binding that declares the entry. A graph extension sees a scoped parent
 * entry as an [IrBinding.GraphDependency], which doesn't know the class. Resolve those through
 * `IrBindingGraph.implicitClassKeyType`, which passes the owner graph's binding here.
 */
internal fun resolveImplicitClassKeyType(binding: IrBinding): IrType {
  return when (binding) {
    is IrBinding.ConstructorInjected -> binding.type.defaultType
    is IrBinding.ObjectClass -> binding.type.defaultType
    is IrBinding.Alias -> binding.aliasedType.type.rawType().defaultType
    is IrBinding.Provided -> {
      // For @Binds, the implicit type is the single value parameter type.
      val function = binding.providerFactory.function
      val parameterType =
        function.extensionReceiverParameterCompat?.type
          ?: function.regularParameters.firstOrNull()?.type
      if (parameterType == null) {
        reportCompilerBug("Cannot resolve implicit class key type for Provided binding $binding")
      }
      parameterType.rawType().defaultType
    }
    else ->
      reportCompilerBug(
        "Implicit class keys require a class, binds, or provided binding. Found ${binding::class}.",
      )
  }
}

context(context: IrMetroContext)
internal fun mapKeyType(mapKey: IrAnnotation): IrType {
  val unwrapValues = shouldUnwrapMapKeyValues(mapKey)
  return if (unwrapValues) {
      mapKey.ir.annotationClass.primaryConstructor!!.regularParameters[0].type
    } else {
      mapKey.ir.type
    }
    .removeAnnotations()
    .normalizeToKClassIfJavaClass()
}
