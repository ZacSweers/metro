// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.parameters

import dev.drewhamilton.poko.Poko
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.fir.injectedFunctionSource
import dev.zacsweers.metro.compiler.generatedContextParameterName
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.NOOP_TYPE_REMAPPER
import dev.zacsweers.metro.compiler.ir.annotationsCompat
import dev.zacsweers.metro.compiler.ir.annotationsIn
import dev.zacsweers.metro.compiler.ir.asCanonicalProviderKey
import dev.zacsweers.metro.compiler.ir.asContextualTypeKey
import dev.zacsweers.metro.compiler.ir.constArgumentOfTypeAt
import dev.zacsweers.metro.compiler.ir.hasMetroDefault
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.qualifierAnnotation
import dev.zacsweers.metro.compiler.ir.rawType
import dev.zacsweers.metro.compiler.ir.regularParameters
import dev.zacsweers.metro.compiler.ir.remapType
import dev.zacsweers.metro.compiler.letIf
import dev.zacsweers.metro.compiler.reportCompilerBug
import dev.zacsweers.metro.compiler.singleOrNullUnlessMultiple
import dev.zacsweers.metro.compiler.symbols.Symbols
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrTypeParameter
import org.jetbrains.kotlin.ir.declarations.IrTypeParametersContainer
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.isPropertyAccessor
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.callableId
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.parentClassOrNull
import org.jetbrains.kotlin.ir.util.remapTypeParameters
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames.UNDERSCORE_FOR_UNUSED_VAR

@Poko
internal class Parameter
private constructor(
  val kind: IrParameterKind,
  val name: Name,
  val originalName: Name,
  val contextualTypeKey: IrContextualTypeKey,
  val isAssisted: Boolean,
  val assistedIdentifier: String,
  val assistedParameterKey: AssistedParameterKey,
  val isGraphInstance: Boolean,
  val isBindsInstance: Boolean,
  val isIncludes: Boolean,
  val isMember: Boolean,
  val ir: IrDeclarationWithName?,
) : Comparable<Parameter> {
  val typeKey: IrTypeKey = contextualTypeKey.typeKey
  val type: IrType = contextualTypeKey.typeKey.type
  val isWrappedInProvider: Boolean = contextualTypeKey.isWrappedInProvider
  val isWrappedInLazy: Boolean = contextualTypeKey.isWrappedInLazy
  val isLazyWrappedInProvider: Boolean = contextualTypeKey.isLazyWrappedInProvider
  val hasDefault: Boolean = contextualTypeKey.hasDefault

  val asValueParameter: IrValueParameter
    get() {
      return when (ir) {
        is IrValueParameter -> ir
        is IrProperty ->
          ir.setter?.nonDispatchParameters?.single()
            ?: reportCompilerBug("No getter for property $ir")
        is IrFunction ->
          ir.nonDispatchParameters.singleOrNull()
            ?: reportCompilerBug("No or too many value parameters for function $ir")
        else -> reportCompilerBug("Not a value parameter! Was $ir")
      }
    }

  val asFunction: IrFunction
    get() = ir as? IrFunction ?: reportCompilerBug("Not a function! Was $ir")

  val asProperty: IrProperty
    get() = ir as? IrProperty ?: reportCompilerBug("Not a property! Was $ir")

  private val cachedToString by irLazy {
    buildString {
      contextualTypeKey.typeKey.qualifier?.let {
        append(it)
        append(' ')
      }
      append(name)
      append(':')
      append(' ')
      append(contextualTypeKey.render(short = true, includeQualifier = false))
    }
  }

  override fun toString(): String = cachedToString

  fun copy(
    kind: IrParameterKind = this.kind,
    name: Name = this.name,
    originalName: Name = this.originalName,
    contextualTypeKey: IrContextualTypeKey = this.contextualTypeKey,
    isAssisted: Boolean = this.isAssisted,
    assistedIdentifier: String = this.assistedIdentifier,
    assistedParameterKey: AssistedParameterKey =
      AssistedParameterKey(contextualTypeKey.typeKey, assistedIdentifier),
    isGraphInstance: Boolean = this.isGraphInstance,
    isBindsInstance: Boolean = this.isBindsInstance,
    isIncludes: Boolean = this.isIncludes,
    isMember: Boolean = this.isMember,
    ir: IrDeclarationWithName? = this.ir,
  ) =
    Parameter(
      kind = kind,
      name = name,
      originalName = originalName,
      contextualTypeKey = contextualTypeKey,
      isAssisted = isAssisted,
      assistedIdentifier = assistedIdentifier,
      assistedParameterKey = assistedParameterKey,
      isGraphInstance = isGraphInstance,
      isBindsInstance = isBindsInstance,
      isIncludes = isIncludes,
      isMember = isMember,
      ir = ir,
    )

  override fun compareTo(other: Parameter): Int = COMPARATOR.compare(this, other)

  // @Assisted parameters are equal if the type and the identifier match. This subclass makes
  // diffing the parameters easier.
  data class AssistedParameterKey(val typeKey: IrTypeKey, val assistedIdentifier: String) {
    companion object {
      context(context: IrMetroContext)
      fun IrValueParameter.toAssistedParameterKey(
        symbols: Symbols,
        typeKey: IrTypeKey,
      ): AssistedParameterKey {
        val assistedAnnotation = annotationsIn(symbols.assistedAnnotations).singleOrNull()
        // Custom/interop annotations (e.g. Dagger's @Assisted) always use param names.
        // For Metro's native @Assisted or no annotation (factory method params), the flag controls
        // whether param names are used as identifiers.
        val isNativeMetroAssisted =
          assistedAnnotation != null &&
            assistedAnnotation.symbol.owner.parentAsClass.classId == symbols.classIds.metroAssisted
        val paramName = name.asString()
        val identifier =
          if (isNativeMetroAssisted) {
            paramName
          } else {
            assistedAnnotation?.constArgumentOfTypeAt<String>(0)?.takeUnless { it.isBlank() }
              ?: paramName
          }
        return AssistedParameterKey(typeKey = typeKey, assistedIdentifier = identifier)
      }
    }
  }

  companion object {
    private val COMPARATOR =
      compareBy<Parameter> { it.kind }
        .thenBy { it.name }
        .thenBy { it.originalName }
        .thenBy { it.typeKey }
        .thenBy { it.assistedIdentifier }

    fun regular(
      kind: IrParameterKind,
      name: Name,
      contextualTypeKey: IrContextualTypeKey,
      isAssisted: Boolean,
      isGraphInstance: Boolean,
      isBindsInstance: Boolean,
      isIncludes: Boolean,
      assistedIdentifier: String,
      assistedParameterKey: AssistedParameterKey =
        AssistedParameterKey(contextualTypeKey.typeKey, assistedIdentifier),
      ir: IrValueParameter?,
    ): Parameter {
      return Parameter(
        kind = kind,
        name = name,
        contextualTypeKey = contextualTypeKey,
        isAssisted = isAssisted,
        isGraphInstance = isGraphInstance,
        isBindsInstance = isBindsInstance,
        isIncludes = isIncludes,
        assistedIdentifier = assistedIdentifier,
        assistedParameterKey = assistedParameterKey,
        ir = ir,
        originalName = name,
        isMember = false,
      )
    }

    fun member(
      kind: IrParameterKind,
      name: Name,
      contextualTypeKey: IrContextualTypeKey,
      originalName: Name,
      // Can be a property, parameter, or a function
      ir: IrDeclarationWithName?,
    ): Parameter {
      return Parameter(
        kind = kind,
        name = name,
        contextualTypeKey = contextualTypeKey,
        originalName = originalName,
        ir = ir,
        isAssisted = false,
        assistedIdentifier = "",
        assistedParameterKey = AssistedParameterKey(contextualTypeKey.typeKey, ""),
        isBindsInstance = false,
        isGraphInstance = false,
        isIncludes = false,
        isMember = true,
      )
    }
  }
}

context(context: IrMetroContext)
internal fun List<IrValueParameter>.mapToConstructorParameters(
  remapper: TypeRemapper = NOOP_TYPE_REMAPPER,
  assistedParameters: Set<Name>? = null,
): List<Parameter> {
  return map { valueParameter ->
    valueParameter.toConstructorParameter(
      valueParameter.kind,
      remapper,
      assistedParameters?.contains(valueParameter.name),
    )
  }
}

context(context: IrMetroContext)
internal fun IrValueParameter.toConstructorParameter(
  kind: IrParameterKind = IrParameterKind.Regular,
  remapper: TypeRemapper = NOOP_TYPE_REMAPPER,
  isAssistedInFir: Boolean? = null,
): Parameter {
  // Remap type parameters in underlying types to the new target container. This is important for
  // type mangling
  val declaredType = remapper.remapType(this@toConstructorParameter.type)

  val contextKey =
    declaredType.asContextualTypeKey(
      qualifierAnnotation(),
      hasMetroDefault(),
      patchMutableCollections = false,
      declaration = this,
    )

  // Only interop annotations can override the parameter name with an explicit identifier.
  val needsIdentifier = isAssistedInFir == true && context.metroSymbols.assistedAnnotations.size > 1
  val assistedAnnotation =
    if (isAssistedInFir == null || needsIdentifier) {
      annotationsIn(context.metroSymbols.assistedAnnotations)
        .singleOrNullUnlessMultiple(
          {
            reportCompilerBug("Multiple @Assisted annotations on parameter $this")
          },
        )
    } else {
      null
    }

  var isProvides = false
  var isIncludes = false
  for (annotation in annotationsCompat()) {
    val classId = annotation.symbol.owner.parentAsClass.classId
    when (classId) {
      in context.metroSymbols.classIds.providesAnnotations -> {
        isProvides = true
      }
      in context.metroSymbols.classIds.includes -> {
        isIncludes = true
      }

      else -> continue
    }
  }

  val isNativeMetroAssisted =
    assistedAnnotation != null &&
      assistedAnnotation.symbol.owner.parentAsClass.classId ==
        context.metroSymbols.classIds.metroAssisted

  val paramName = name.asString()
  val assistedIdentifier =
    if (isNativeMetroAssisted) {
      paramName
    } else {
      assistedAnnotation?.constArgumentOfTypeAt<String>(0)?.takeUnless { it.isBlank() } ?: paramName
    }

  val adjustedName =
    name.letIf(kind == IrParameterKind.Context && name == UNDERSCORE_FOR_UNUSED_VAR) {
      generatedContextParameterName(type.rawType().classIdOrFail)
    }
  return Parameter.regular(
    kind = kind,
    name = adjustedName,
    contextualTypeKey = contextKey,
    isAssisted = isAssistedInFir ?: (assistedAnnotation != null),
    assistedIdentifier = assistedIdentifier,
    isGraphInstance = false,
    isBindsInstance = isProvides,
    isIncludes = isIncludes,
    ir = this,
  )
}

context(context: IrMetroContext)
internal fun List<IrValueParameter>.mapToMemberInjectParameters(
  nameAllocator: NameAllocator,
  typeParameterRemapper: ((IrType) -> IrType)? = null,
): List<Parameter> {
  return map { valueParameter ->
    valueParameter.toMemberInjectParameter(
      uniqueName = nameAllocator.newName(valueParameter.name.asString()).asName(),
      kind = IrParameterKind.Regular,
      typeParameterRemapper = typeParameterRemapper,
    )
  }
}

context(context: IrMetroContext)
internal fun IrProperty.toMemberInjectParameter(
  uniqueName: Name,
  kind: IrParameterKind = IrParameterKind.Regular,
  typeParameterRemapper: ((IrType) -> IrType)? = null,
): Parameter {
  val propertyType =
    getter?.returnType ?: backingField?.type ?: reportCompilerBug("No getter or backing field!")

  // Remap type parameters in underlying types to the new target container. This is important for
  // type mangling
  val declaredType = typeParameterRemapper?.invoke(propertyType) ?: propertyType

  // TODO warn if it's anything other than null for now?
  // Check lateinit because they will report having a getter/body even though they're not actually
  // implemented for our needs
  val defaultValue =
    if (isLateinit) {
      null
    } else {
      getter?.body ?: backingField?.initializer
    }
  val contextKey =
    declaredType.asContextualTypeKey(
      with(context) { qualifierAnnotation() },
      defaultValue != null,
      patchMutableCollections = false,
      declaration = this,
    )

  return Parameter.member(
    kind = kind,
    name = uniqueName,
    originalName = name,
    contextualTypeKey = contextKey,
    ir = this,
  )
}

context(context: IrMetroContext)
internal fun IrValueParameter.toMemberInjectParameter(
  uniqueName: Name,
  kind: IrParameterKind = IrParameterKind.Regular,
  typeParameterRemapper: ((IrType) -> IrType)? = null,
): Parameter {
  // Remap type parameters in underlying types to the new target container. This is important for
  // type mangling
  val declaredType =
    typeParameterRemapper?.invoke(this@toMemberInjectParameter.type)
      ?: this@toMemberInjectParameter.type

  val contextKey =
    declaredType.asContextualTypeKey(
      with(context) { qualifierAnnotation() },
      defaultValue != null,
      patchMutableCollections = false,
      declaration = this,
    )

  return Parameter.member(
    kind = kind,
    name = uniqueName,
    originalName = name,
    contextualTypeKey = contextKey,
    ir = this,
  )
}

context(context: IrMetroContext)
internal fun IrFunction.memberInjectParameters(
  nameAllocator: NameAllocator,
  parentClass: IrClass = parentClassOrNull!!,
  originClass: IrTypeParametersContainer? = null,
): Parameters {
  val mapper =
    if (originClass != null) {
      val typeParameters = parentClass.typeParameters
      val srcToDstParameterMap: Map<IrTypeParameter, IrTypeParameter> =
        originClass.typeParameters.zip(typeParameters).associate { [src, target] -> src to target }
      // Returning this inline breaks kotlinc for some reason
      val innerMapper: ((IrType) -> IrType) = { type ->
        type.remapTypeParameters(originClass, parentClass, srcToDstParameterMap)
      }
      innerMapper
    } else {
      null
    }

  val valueParams =
    if (isPropertyAccessor) {
      val property = propertyIfAccessorCompat as IrProperty
      listOf(
        property.toMemberInjectParameter(
          uniqueName = nameAllocator.newName(property.name.asString()).asName(),
          kind = IrParameterKind.Regular,
          typeParameterRemapper = mapper,
        ),
      )
    } else {
      regularParameters.mapToMemberInjectParameters(
        nameAllocator = nameAllocator,
        typeParameterRemapper = mapper,
      )
    }

  return Parameters(
    callableId = callableId,
    instance = null,
    regularParameters = valueParams,
    // TODO not supported for now
    extensionReceiver = null,
    contextParameters = emptyList(),
    ir = this,
  )
}

internal fun Parameter.remapTypes(remapper: TypeRemapper): Parameter =
  copy(contextualTypeKey = contextualTypeKey.remapType(remapper))

/**
 * Returns the provider type stored by a generated factory.
 *
 * Direct interop provider requests without defaults keep their requested type. Function types and
 * other requests use a canonical provider so each factory invocation can create fresh values and
 * lazy wrappers. Map value wrappers remain part of the binding key.
 */
context(context: IrMetroContext)
internal fun Parameter.toFactoryProviderKey(
  defaultUsesSuspendProvider: Boolean = false,
): IrContextualTypeKey {
  // An injected function already stores the canonical provider. Its nullability records absence.
  if (hasDefault && (ir?.parent as? IrConstructor)?.parentAsClass?.injectedFunctionSource != null) {
    return contextualTypeKey
  }

  val wrappedType = contextualTypeKey.wrappedType
  if (!hasDefault && wrappedType.keepsDeclaredFactoryProviderType()) {
    return contextualTypeKey
  }
  val usesSuspendProvider = wrappedType.usesSuspendProvider(defaultUsesSuspendProvider)
  return contextualTypeKey.asCanonicalProviderKey(usesSuspendProvider)
}

/**
 * Deduplicates parameters by [toFactoryProviderKey], keeping one parameter per unique normalized
 * key. Parameters that are always kept (never deduped):
 * - Assisted parameters: each is a distinct caller-provided value
 * - Parameters with [IrContextualTypeKey.hasDefault]: their defaults may differ
 */
context(context: IrMetroContext)
internal fun List<Parameter>.dedupeParameters(
  defaultUsesSuspendProvider: Boolean = false,
): List<Parameter> {
  val seenKeys = HashSet<IrContextualTypeKey>(size)
  return buildList {
    for (param in this@dedupeParameters) {
      if (
        param.isAssisted ||
          param.hasDefault ||
          seenKeys.add(param.toFactoryProviderKey(defaultUsesSuspendProvider))
      ) {
        add(param)
      }
    }
  }
}
