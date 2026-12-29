// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.graph.BaseContextualTypeKey
import dev.zacsweers.metro.compiler.graph.WrappedType
import dev.zacsweers.metro.compiler.graph.WrappedType.Canonical
import dev.zacsweers.metro.compiler.graph.WrappedType.Provider
import dev.zacsweers.metro.compiler.ir.parameters.wrapInProvider
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.mergeNullability
import org.jetbrains.kotlin.ir.types.typeOrFail
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.types.typeWithArguments
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.isFromJava
import org.jetbrains.kotlin.ir.util.render
import org.jetbrains.kotlin.ir.util.resolveFakeOverrideMaybeAbstract
import org.jetbrains.kotlin.name.StandardClassIds

/** A class that represents a type with contextual information. */
internal class IrContextualTypeKey(
  override val typeKey: IrTypeKey,
  override val wrappedType: WrappedType<IrType>,
  override val hasDefault: Boolean = false,
  override val rawType: IrType? = null,
) : BaseContextualTypeKey<IrType, IrTypeKey, IrContextualTypeKey> {

  private var cachedRender: String? = null
  private var cachedHashCode: Int = 0

  context(metroContext: IrMetroContext)
  fun withIrTypeKey(typeKey: IrTypeKey, rawType: IrType? = null): IrContextualTypeKey {
    return IrContextualTypeKey(
      typeKey,
      wrappedType.withCanonicalType(typeKey.type),
      hasDefault,
      rawType ?: wrappedType.toIrType(),
    )
  }

  override fun render(
    short: Boolean,
    includeQualifier: Boolean,
    useRelativeClassNames: Boolean,
  ): String =
    renderKey(short, includeQualifier, useRelativeClassNames, omitDefaultedArguments = false)

  /**
   * Renders the same key as [render] for an error report. The qualifier leaves out the arguments
   * its use site didn't write. See [IrAnnotation.renderForDiagnostic].
   */
  override fun renderDiagnostic(
    short: Boolean,
    includeQualifier: Boolean,
    useRelativeClassNames: Boolean,
  ): String =
    renderKey(short, includeQualifier, useRelativeClassNames, omitDefaultedArguments = true)

  /**
   * [toString], report files and graph metadata print the text with [omitDefaultedArguments] off.
   * That text must stay stable.
   */
  private fun renderKey(
    short: Boolean,
    includeQualifier: Boolean,
    useRelativeClassNames: Boolean,
    omitDefaultedArguments: Boolean,
  ): String = buildString {
    val qualifier =
      typeKey.qualifier
        .takeIf { includeQualifier }
        ?.render(
          short,
          useRelativeClassNames = useRelativeClassNames,
          omitDefaultedArguments = omitDefaultedArguments,
        )

    append(
      wrappedType.render(qualifier) { type ->
        type.render(short, useRelativeClassNames = useRelativeClassNames)
      },
    )
    if (hasDefault) {
      append(" = ...")
    }
  }

  context(context: IrMetroContext)
  fun toIrType(): IrType {
    rawType?.let {
      // Already cached it, use it
      return it
    }

    return when (val wt = wrappedType) {
      is Canonical -> wt.type
      is Provider -> {
        val innerType = IrContextualTypeKey(typeKey, wt.innerType, hasDefault).toIrType()
        innerType.wrapInProvider(context.builtinsFinderCompat().findClass(wt.providerType)!!)
      }

      is WrappedType.SuspendProvider -> {
        val innerType = IrContextualTypeKey(typeKey, wt.innerType, hasDefault).toIrType()
        innerType.wrapInProvider(context.builtinsFinderCompat().findClass(wt.providerType)!!)
      }

      is WrappedType.SuspendLazy -> {
        val innerType = IrContextualTypeKey(typeKey, wt.innerType, hasDefault).toIrType()
        innerType.wrapInProvider(context.builtinsFinderCompat().findClass(wt.lazyType)!!)
      }

      is WrappedType.Lazy -> {
        val innerType = IrContextualTypeKey(typeKey, wt.innerType, hasDefault).toIrType()
        innerType.wrapInProvider(context.builtinsFinderCompat().findClass(wt.lazyType)!!)
      }

      is WrappedType.Map -> wt.toIrType()
    }
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (javaClass != other?.javaClass) return false

    other as IrContextualTypeKey

    if (typeKey != other.typeKey) return false
    if (wrappedType != other.wrappedType) return false

    return true
  }

  override fun hashCode(): Int {
    var h = cachedHashCode
    if (h == 0) {
      h = typeKey.hashCode()
      h = 31 * h + wrappedType.hashCode()
      cachedHashCode = h
    }
    return h
  }

  override fun toString(): String {
    var result = cachedRender
    if (result == null) {
      result = render(short = false)
      cachedRender = result
    }
    return result
  }

  // TODO cache these in DependencyGraphTransformer or shared transformer data
  companion object {
    context(context: IrMetroContext)
    fun from(
      function: IrSimpleFunction,
      type: IrType = function.returnType,
      wrapInProvider: Boolean = false,
      patchMutableCollections: Boolean = false,
      hasDefaultOverride: Boolean = false,
    ): IrContextualTypeKey {
      val typeToConvert =
        if (wrapInProvider) {
          type.wrapInProvider(context.metroSymbols.metroProvider)
        } else {
          type
        }
      return typeToConvert.asContextualTypeKey(
        with(context) {
          function.correspondingPropertySymbol?.owner?.qualifierAnnotation()
            ?: function.qualifierAnnotation()
        },
        hasDefaultOverride,
        patchMutableCollections,
        declaration = function,
      )
    }

    /**
     * [hasDefault] lets a caller use a default that [parameter] inherits from an overridden one.
     */
    context(context: IrMetroContext)
    fun from(
      parameter: IrValueParameter,
      type: IrType = parameter.type,
      hasDefault: Boolean = parameter.hasMetroDefault(),
    ): IrContextualTypeKey {
      return type.asContextualTypeKey(
        qualifierAnnotation = with(context) { parameter.qualifierAnnotation() },
        hasDefault = hasDefault,
        patchMutableCollections = false,
        declaration = parameter,
      )
    }

    fun create(
      typeKey: IrTypeKey,
      isWrappedInProvider: Boolean = false,
      isWrappedInSuspendProvider: Boolean = false,
      isWrappedInLazy: Boolean = false,
      isLazyWrappedInProvider: Boolean = false,
      hasDefault: Boolean = false,
      rawType: IrType? = null,
    ): IrContextualTypeKey {
      val rawClassId = rawType?.rawTypeOrNull()?.classId
      val baseType = baseWrappedType(typeKey.type)
      val wrappedType =
        when {
          isLazyWrappedInProvider -> {
            val lazyType =
              rawType!!.requireSimpleType().arguments.single().typeOrFail.rawType().classIdOrFail
            Provider(WrappedType.Lazy(baseType, lazyType), rawClassId!!)
          }

          isWrappedInProvider -> {
            Provider(baseType, rawClassId!!)
          }

          isWrappedInSuspendProvider -> {
            WrappedType.SuspendProvider(baseType, rawClassId!!)
          }

          isWrappedInLazy -> {
            WrappedType.Lazy(baseType, rawClassId!!)
          }

          else -> {
            baseType
          }
        }

      return IrContextualTypeKey(
        typeKey = typeKey,
        wrappedType = wrappedType,
        hasDefault = hasDefault,
        rawType = rawType,
      )
    }

    /**
     * Creates the appropriate base [WrappedType] for the given type. For Map types, creates
     * [WrappedType.Map] to ensure consistent representation with parameter analysis in
     * [asContextualTypeKey]/[asWrappedType].
     */
    private fun baseWrappedType(type: IrType): WrappedType<IrType> {
      if (type is IrSimpleType && type.arguments.size == 2) {
        if (type.classOrNull?.owner?.classId == StandardClassIds.Map) {
          if (type.hasStarArgument()) {
            return Canonical(type)
          }

          return WrappedType.Map(
            type.arguments[0].typeOrFail,
            Canonical(type.arguments[1].typeOrFail),
          ) {
            type
          }
        }
      }
      return Canonical(type)
    }

    /** Left for backward compat */
    operator fun invoke(typeKey: IrTypeKey, hasDefault: Boolean = false): IrContextualTypeKey {
      return create(typeKey, hasDefault = hasDefault)
    }
  }
}

context(context: IrMetroContext)
internal fun IrContextualTypeKey.stripIfLazy(): IrContextualTypeKey {
  return if (wrappedType !is WrappedType.Lazy) {
    this
  } else {
    IrContextualTypeKey(
      typeKey,
      wrappedType.innerType,
      hasDefault,
      rawType?.requireSimpleType()?.arguments?.single()?.typeOrFail,
    )
  }
}

context(context: IrMetroContext)
internal fun IrContextualTypeKey.stripProvider(): IrContextualTypeKey {
  return if (wrappedType !is Provider) {
    this
  } else {
    IrContextualTypeKey(
      typeKey,
      wrappedType.innerType,
      hasDefault,
      rawType?.requireSimpleType()?.arguments?.single()?.typeOrFail,
    )
  }
}

/**
 * Strips outer Provider/Lazy wrapping while preserving inner structure like map value types. This
 * is used for property lookup where the outer wrapping determines access type (scalar vs provider)
 * but the inner structure (e.g., Map<K, V> vs Map<K, Provider<V>>) determines the binding variant.
 */
context(context: IrMetroContext)
internal fun IrContextualTypeKey.stripSuspendProvider(): IrContextualTypeKey {
  return if (wrappedType !is WrappedType.SuspendProvider) {
    this
  } else {
    IrContextualTypeKey(
      typeKey,
      wrappedType.innerType,
      hasDefault,
      rawType?.requireSimpleType()?.arguments?.single()?.typeOrFail,
    )
  }
}

context(context: IrMetroContext)
internal fun IrContextualTypeKey.stripSuspendLazy(): IrContextualTypeKey {
  return if (wrappedType !is WrappedType.SuspendLazy) {
    this
  } else {
    IrContextualTypeKey(
      typeKey,
      wrappedType.innerType,
      hasDefault,
      rawType?.requireSimpleType()?.arguments?.single()?.typeOrFail,
    )
  }
}

context(context: IrMetroContext)
internal fun IrContextualTypeKey.stripOuterProviderOrLazy(): IrContextualTypeKey {
  return when (wrappedType) {
    is Provider -> stripProvider()
    is WrappedType.SuspendProvider -> stripSuspendProvider()
    is WrappedType.SuspendLazy -> stripSuspendLazy()
    is WrappedType.Lazy -> stripIfLazy()
    else -> this
  }
}

/**
 * Strips all outer wrapper layers (Provider/Lazy/SuspendProvider/SuspendLazy, however nested) down
 * to the canonical contextual key. Inner structure like `Map<K, Provider<V>>` is preserved.
 */
context(context: IrMetroContext)
internal fun IrContextualTypeKey.canonicalize(): IrContextualTypeKey {
  var current = this
  while (current.isWrapped) {
    current = current.stripOuterProviderOrLazy()
  }
  return current
}

context(context: IrMetroContext)
internal fun IrContextualTypeKey.wrapInProvider(): IrContextualTypeKey =
  wrapInProvider(context.metroSymbols.metroProvider.owner)

internal fun IrContextualTypeKey.wrapInProvider(providerType: IrClass): IrContextualTypeKey {
  val providerClassId = providerType.classIdOrFail
  return if (wrappedType is Provider) {
    if (wrappedType.providerType == providerClassId) {
      this
    } else {
      IrContextualTypeKey(
        typeKey,
        Provider(wrappedType.innerType, providerClassId),
        hasDefault,
        rawType?.let {
          // New type with the original type's arguments
          providerType.symbol.typeWithArguments(it.requireSimpleType().arguments)
        },
      )
    }
  } else {
    IrContextualTypeKey(
      typeKey,
      Provider(wrappedType, providerClassId),
      hasDefault,
      rawType?.let { providerType.typeWith(it) },
    )
  }
}

context(context: IrMetroContext)
internal fun IrContextualTypeKey.wrapInSuspendProvider(): IrContextualTypeKey {
  val suspendProviderType = context.metroSymbols.metroSuspendProvider.owner
  return if (wrappedType is WrappedType.SuspendProvider) {
    this
  } else {
    IrContextualTypeKey(
      typeKey,
      WrappedType.SuspendProvider(wrappedType, suspendProviderType.classIdOrFail),
      hasDefault,
      rawType?.let { suspendProviderType.typeWith(it) },
    )
  }
}

/** Normalizes the outer scalar stack to a canonical Metro Provider or SuspendProvider key. */
context(context: IrMetroContext)
internal fun IrContextualTypeKey.asCanonicalProviderKey(
  usesSuspendProvider: Boolean,
): IrContextualTypeKey {
  val canonicalKey = canonicalize()
  val providerKey =
    if (usesSuspendProvider) {
      canonicalKey.wrapInSuspendProvider()
    } else {
      canonicalKey.wrapInProvider()
    }
  // Drop the consumer's raw type so toIrType() reconstructs canonical provider storage.
  return IrContextualTypeKey(
    typeKey = providerKey.typeKey,
    wrappedType = providerKey.wrappedType,
    hasDefault = providerKey.hasDefault,
  )
}

context(context: IrMetroContext)
internal fun IrType.implementsProviderType(): Boolean {
  val rawType = rawTypeOrNull() ?: return false
  // For dedicated provider types (Metro, javax, jakarta, dagger, guice), a transitive supertype
  // check is correct — a user class implementing one of those interfaces is a real provider.
  // Function0 is different: many non-provider types (user graph-extension factories, Kotlin
  // function-SAM declarations, etc.) transitively implement Function0 yet are not semantic
  // provider wrappers. So exclude Function0 from the supertype check and only match it when
  // the raw type is literally Function0.
  val nonFunctionProviderTypes = context.metroSymbols.classIds.nonFunctionProviderTypes
  val supertypeMatchClassIds = nonFunctionProviderTypes + MetroIds.ClassIds.commonMetroProviders
  if (rawType.implementsAny(supertypeMatchClassIds)) return true
  return rawType.classId == MetroIds.ClassIds.function0 &&
    MetroIds.ClassIds.function0 in context.metroSymbols.classIds.providerTypes
}

context(context: IrMetroContext)
internal fun IrType.implementsLazyType(): Boolean {
  check(this is IrSimpleType) { "Unrecognized IrType '${javaClass}': ${render()}" }
  val rawTypeClass = rawTypeOrNull() ?: return false
  return rawTypeClass.classId in context.metroSymbols.lazyTypes
}

context(context: IrMetroContext)
internal fun IrType.asContextualTypeKey(
  qualifierAnnotation: IrAnnotation?,
  hasDefault: Boolean,
  patchMutableCollections: Boolean,
  declaration: IrDeclaration?,
): IrContextualTypeKey {
  val declaredType = requireSimpleType(declaration)

  // Analyze the type to determine its wrapped structure
  val wrappedType = declaredType.asWrappedType(patchMutableCollections, declaration)

  val typeKey =
    IrTypeKey(
      when (wrappedType) {
        is Canonical -> wrappedType.type
        else -> wrappedType.canonicalType()
      },
      qualifierAnnotation,
    )

  return IrContextualTypeKey(
    typeKey = typeKey,
    wrappedType = wrappedType,
    hasDefault = hasDefault,
    rawType = this,
  )
}

private fun IrDeclaration?.isJavaCollectionSource(): Boolean {
  val source =
    if (this is IrValueParameter) {
      parent
    } else {
      this
    }
  if (source is IrSimpleFunction && source.isFakeOverride) {
    return source.resolveFakeOverrideMaybeAbstract()?.isFromJava() == true
  }

  return source is IrDeclaration && source.isFromJava()
}

context(context: IrMetroContext)
private fun IrSimpleType.asWrappedType(
  patchMutableCollections: Boolean,
  declaration: IrDeclaration?,
): WrappedType<IrType> {
  // A star has no type to unwrap. Keep the declared type for exact bindings.
  if (hasStarArgument()) {
    return Canonical(canonicalize(patchMutableCollections, context))
  }

  val rawClassId = rawTypeOrNull()?.classId

  // Normalize Java collections before looking for wrappers around map values.
  val isMutableCollection =
    rawClassId == StandardClassIds.MutableMap || rawClassId == StandardClassIds.MutableSet
  if (isMutableCollection && declaration.isJavaCollectionSource()) {
    val collection = patchMutableCollections()
    if (collection !== this) {
      return collection.asWrappedType(patchMutableCollections, declaration)
    }
  }

  if (rawClassId == StandardClassIds.Map && arguments.size == 2) {
    val keyType = arguments[0]
    val valueType = arguments[1]

    // Recursively analyze the value type
    val valueWrappedType =
      valueType.typeOrFail.requireSimpleType().asWrappedType(patchMutableCollections, declaration)

    val canonicalKeyType = keyType.typeOrFail

    // The map keeps its own nullability when we strip wrappers from its values.
    val canonicalMap =
      context.irBuiltIns.mapClass
        .typeWith(canonicalKeyType, valueWrappedType.canonicalType())
        .mergeNullability(this)
    return WrappedType.Map(canonicalKeyType, valueWrappedType) { canonicalMap }
  }

  // Check if this is a Provider type
  if (rawClassId in context.metroSymbols.providerTypes) {
    val innerType = arguments[0].typeOrFail

    // Recursively analyze the inner type
    val innerWrappedType =
      innerType.requireSimpleType(declaration).asWrappedType(patchMutableCollections, declaration)

    return Provider(innerWrappedType, rawClassId!!)
  }

  // Check if this is a SuspendProvider type
  if (rawClassId in context.metroSymbols.suspendProviderModelingTypes) {
    val innerType = arguments[0].typeOrFail

    // Recursively analyze the inner type
    val innerWrappedType =
      innerType.requireSimpleType(declaration).asWrappedType(patchMutableCollections, declaration)

    return WrappedType.SuspendProvider(innerWrappedType, rawClassId!!)
  }

  // Check if this is a SuspendLazy type
  if (rawClassId in context.metroSymbols.suspendLazyTypes) {
    val innerType = arguments[0].typeOrFail

    // Recursively analyze the inner type
    val innerWrappedType =
      innerType.requireSimpleType(declaration).asWrappedType(patchMutableCollections, declaration)

    return WrappedType.SuspendLazy(innerWrappedType, rawClassId!!)
  }

  // Check if this is a Lazy type
  if (rawClassId in context.metroSymbols.lazyTypes) {
    val innerType = arguments[0].typeOrFail

    // Recursively analyze the inner type
    val innerWrappedType =
      innerType.requireSimpleType(declaration).asWrappedType(patchMutableCollections, declaration)

    return WrappedType.Lazy(innerWrappedType, rawClassId!!)
  }

  // If it's not a special type, it's a canonical type
  return Canonical(canonicalize(patchMutableCollections, context))
}

context(context: IrMetroContext)
internal fun WrappedType<IrType>.toIrType(): IrType {
  return when (this) {
    is Canonical -> type
    is Provider -> {
      val innerIrType = innerType.toIrType()
      val providerType = context.builtinsFinderCompat().findClass(providerType)!!
      providerType.typeWith(innerIrType)
    }

    is WrappedType.SuspendProvider -> {
      val innerIrType = innerType.toIrType()
      val providerType = context.builtinsFinderCompat().findClass(providerType)!!
      providerType.typeWith(innerIrType)
    }

    is WrappedType.SuspendLazy -> {
      val innerIrType = innerType.toIrType()
      val lazyType = context.builtinsFinderCompat().findClass(lazyType)!!
      lazyType.typeWith(innerIrType)
    }

    is WrappedType.Lazy -> {
      val innerIrType = innerType.toIrType()
      val lazyType = context.builtinsFinderCompat().findClass(lazyType)!!
      lazyType.typeWith(innerIrType)
    }

    is WrappedType.Map -> {
      val keyIrType = keyType
      val valueIrType = valueType.toIrType()
      context.irBuiltIns.mapClass.typeWith(keyIrType, valueIrType).mergeNullability(type())
    }
  }
}

internal fun WrappedType<IrType>.remapType(remapper: TypeRemapper): WrappedType<IrType> {
  return when (this) {
    is Canonical -> Canonical(remapper.remapType(type))
    is Provider -> {
      Provider(innerType.remapType(remapper), providerType)
    }

    is WrappedType.SuspendProvider -> {
      WrappedType.SuspendProvider(innerType.remapType(remapper), providerType)
    }

    is WrappedType.SuspendLazy -> {
      WrappedType.SuspendLazy(innerType.remapType(remapper), lazyType)
    }

    is WrappedType.Lazy -> {
      WrappedType.Lazy(innerType.remapType(remapper), lazyType)
    }

    is WrappedType.Map -> {
      WrappedType.Map(remapper.remapType(keyType), valueType.remapType(remapper)) {
        remapper.remapType(type())
      }
    }
  }
}

internal fun IrContextualTypeKey.remapType(remapper: TypeRemapper): IrContextualTypeKey {
  return IrContextualTypeKey(
    typeKey.remapTypes(remapper),
    wrappedType.remapType(remapper),
    hasDefault,
    rawType?.let { remapper.remapType(it) },
  )
}

internal fun WrappedType<IrType>.withCanonicalType(type: IrType): WrappedType<IrType> {
  return when (this) {
    is Canonical -> Canonical(type)
    is Provider -> Provider(innerType.withCanonicalType(type), providerType)
    is WrappedType.SuspendProvider ->
      WrappedType.SuspendProvider(innerType.withCanonicalType(type), providerType)
    is WrappedType.SuspendLazy ->
      WrappedType.SuspendLazy(innerType.withCanonicalType(type), lazyType)
    is WrappedType.Lazy -> WrappedType.Lazy(innerType.withCanonicalType(type), lazyType)
    is WrappedType.Map -> {
      val simpleType = type.requireSimpleType()
      WrappedType.Map(
        keyType = simpleType.arguments[0].typeOrFail,
        valueType = valueType.withCanonicalType(simpleType.arguments[1].typeOrFail),
        type = { type },
      )
    }
  }
}
