// Copyright (C) 2024 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.parameters

import dev.drewhamilton.poko.Poko
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.compareTo
import dev.zacsweers.metro.compiler.compat.propertyIfAccessorCompat
import dev.zacsweers.metro.compiler.fir.generators.firInjectedConstructor
import dev.zacsweers.metro.compiler.ir.IrAnnotation
import dev.zacsweers.metro.compiler.ir.IrAnnotationContext
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.MetroSimpleFunction
import dev.zacsweers.metro.compiler.ir.NOOP_TYPE_REMAPPER
import dev.zacsweers.metro.compiler.ir.contextParameters
import dev.zacsweers.metro.compiler.ir.deepCopyWithSymbols
import dev.zacsweers.metro.compiler.ir.extensionReceiverParameterCompat
import dev.zacsweers.metro.compiler.ir.invalidFactoryParameters
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.isExternalParent
import dev.zacsweers.metro.compiler.ir.rawTypeOrNull
import dev.zacsweers.metro.compiler.ir.regularParameters
import org.jetbrains.kotlin.descriptors.isObject
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.isPropertyAccessor
import org.jetbrains.kotlin.ir.types.isUnit
import org.jetbrains.kotlin.ir.util.TypeRemapper
import org.jetbrains.kotlin.ir.util.callableId
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.CallableId.Companion.PACKAGE_FQ_NAME_FOR_LOCAL
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames

@Poko
internal class Parameters(
  val callableId: CallableId,
  val dispatchReceiverParameter: Parameter?,
  val extensionReceiverParameter: Parameter?,
  val regularParameters: List<Parameter>,
  val contextParameters: List<Parameter>,
  @Poko.Skip val ir: IrFunction? = null,
) : Comparable<Parameters> {

  val isProperty: Boolean
    get() = ir?.isPropertyAccessor == true

  val irProperty: IrProperty?
    get() {
      return if (isProperty) {
        (ir as IrSimpleFunction).propertyIfAccessorCompat as? IrProperty
      } else {
        null
      }
    }

  /**
   * Uses Kotlin's IR order: context parameters, the extension receiver, then regular parameters.
   */
  val nonDispatchParameters: List<Parameter> by irLazy {
    buildList {
      addAll(contextParameters)
      extensionReceiverParameter?.let(::add)
      addAll(regularParameters)
    }
  }

  val extensionOrFirstParameter: Parameter?
    get() = extensionReceiverParameter ?: nonDispatchParameters.firstOrNull()

  val allParameters: List<Parameter> by irLazy {
    buildList {
      dispatchReceiverParameter?.let(::add)
      addAll(nonDispatchParameters)
    }
  }

  fun copy(
    callableId: CallableId = this.callableId,
    dispatchReceiverParameter: Parameter? = this.dispatchReceiverParameter,
    extensionReceiverParameter: Parameter? = this.extensionReceiverParameter,
    regularParameters: List<Parameter> = this.regularParameters,
    contextParameters: List<Parameter> = this.contextParameters,
    ir: IrFunction? = this.ir,
  ): Parameters {
    return Parameters(
      callableId,
      dispatchReceiverParameter,
      extensionReceiverParameter,
      regularParameters,
      contextParameters,
      ir,
    )
  }

  val parametersMap by irLazy { allParameters.associateBy { it.name } }

  operator fun get(name: Name): Parameter? = parametersMap[name]

  fun withCallableId(callableId: CallableId): Parameters {
    return Parameters(
      callableId,
      dispatchReceiverParameter,
      extensionReceiverParameter,
      regularParameters,
      contextParameters,
      ir,
    )
  }

  context(metroContext: IrMetroContext)
  fun overlayQualifiers(qualifiers: List<IrAnnotation?>): Parameters {
    return Parameters(
      callableId = callableId,
      dispatchReceiverParameter = dispatchReceiverParameter,
      extensionReceiverParameter = extensionReceiverParameter,
      regularParameters =
        regularParameters.mapIndexed { i, param ->
          val qualifier = qualifiers[i] ?: return@mapIndexed param
          param.copy(
            contextualTypeKey =
              param.contextualTypeKey.withIrTypeKey(
                param.contextualTypeKey.typeKey.copy(qualifier = qualifier),
              ),
          )
        },
      contextParameters = contextParameters,
      ir = ir,
    )
  }

  private val cachedToString by irLazy {
    buildString {
      if (ir is IrConstructor || regularParameters.firstOrNull()?.isMember == true) {
        append("@Inject ")
      }
      // TODO render context receivers
      if (isProperty) {
        if (irProperty?.isLateinit == true) {
          append("lateinit ")
        }
        append("var ")
      } else if (ir is IrConstructor) {
        append("constructor")
      } else {
        append("fun ")
      }
      dispatchReceiverParameter?.let {
        append(it.typeKey.renderForDiagnostic(short = true, includeQualifier = false))
        append('.')
      }
      extensionReceiverParameter?.let {
        append(it.typeKey.renderForDiagnostic(short = true, includeQualifier = false))
        append('.')
      }
      val name: Name? =
        irProperty?.name
          ?: run {
            if (ir is IrConstructor) {
              null
            } else {
              ir?.name ?: callableId.callableName
            }
          }
      name?.let { append(it) }
      if (!isProperty) {
        append('(')
        regularParameters.joinTo(this)
        append(')')
      }
      ir?.let {
        if (!it.returnType.isUnit()) {
          append(": ")
          val typeKey = IrTypeKey(it.returnType)
          append(typeKey.renderForDiagnostic(short = true, includeQualifier = false))
        }
      }
    }
  }

  fun with(ir: IrFunction): Parameters {
    return Parameters(
      callableId,
      dispatchReceiverParameter,
      extensionReceiverParameter,
      regularParameters,
      contextParameters,
      ir,
    )
  }

  fun with(other: MetroSimpleFunction): Parameters {
    return Parameters(
      callableId,
      dispatchReceiverParameter,
      extensionReceiverParameter,
      regularParameters,
      contextParameters,
      other.ir,
    )
  }

  override fun toString(): String = cachedToString

  fun mergeValueParametersWith(other: Parameters): Parameters {
    return mergeValueParametersWithUntyped(other)
  }

  fun mergeValueParametersWithUntyped(other: Parameters): Parameters {
    return Parameters(
      callableId,
      dispatchReceiverParameter,
      extensionReceiverParameter,
      regularParameters + other.regularParameters,
      contextParameters + other.contextParameters,
    )
  }

  override fun compareTo(other: Parameters): Int = COMPARATOR.compare(this, other)

  companion object {
    private val EMPTY: Parameters =
      Parameters(
        CallableId(PACKAGE_FQ_NAME_FOR_LOCAL, null, SpecialNames.NO_NAME_PROVIDED),
        null,
        null,
        emptyList(),
        emptyList(),
      )

    fun empty(): Parameters = EMPTY

    val COMPARATOR: Comparator<Parameters> =
      compareBy<Parameters> { it.dispatchReceiverParameter }
        .thenBy { it.extensionReceiverParameter }
        .thenComparator { a, b -> a.regularParameters.compareTo(b.regularParameters) }

    operator fun invoke(
      callableId: CallableId,
      instance: Parameter?,
      extensionReceiver: Parameter?,
      regularParameters: List<Parameter>,
      contextParameters: List<Parameter>,
      ir: IrFunction?,
    ): Parameters =
      Parameters(callableId, instance, extensionReceiver, regularParameters, contextParameters, ir)
  }
}

context(context: IrMetroContext)
internal fun IrFunction.parameters(
  remapper: TypeRemapper = NOOP_TYPE_REMAPPER,
  includeObjectDispatchReceivers: Boolean = false,
): Parameters {
  val assistedParameters = (this as? IrConstructor)?.firInjectedConstructor?.assistedParameters

  return Parameters(
    callableId = callableId,
    instance =
      dispatchReceiverParameter
        ?.takeUnless {
          !includeObjectDispatchReceivers && (it.type.rawTypeOrNull()?.kind?.isObject == true)
        }
        ?.toConstructorParameter(IrParameterKind.DispatchReceiver, remapper = remapper),
    extensionReceiver =
      extensionReceiverParameterCompat?.toConstructorParameter(
        IrParameterKind.ExtensionReceiver,
        remapper = remapper,
      ),
    regularParameters = regularParameters.mapToConstructorParameters(remapper, assistedParameters),
    contextParameters = contextParameters.mapToConstructorParameters(remapper),
    ir = this,
  )
}

context(_: IrAnnotationContext)
internal fun Parameters.remapTypes(remapper: TypeRemapper): Parameters {
  if (remapper == NOOP_TYPE_REMAPPER) return this
  return Parameters(
    callableId = callableId,
    instance = dispatchReceiverParameter?.remapTypes(remapper),
    extensionReceiver = extensionReceiverParameter?.remapTypes(remapper),
    regularParameters = regularParameters.map { it.remapTypes(remapper) },
    contextParameters = contextParameters.map { it.remapTypes(remapper) },
    ir = ir?.let { it.deepCopyWithSymbols(it.parent, remapper) },
  )
}

/**
 * Matches the signature's arguments to the producer's `create()` parameters. The producer keeps
 * each default in a separate slot. Its optional binding settings can differ from this graph's. Only
 * repeated required arguments have no matching parameter name.
 */
context(context: IrMetroContext)
internal fun Parameters.factoryArgumentSlots(
  create: IrFunction,
  defaultUsesSuspendProvider: Boolean = false,
  stored: List<IrValueParameter> = create.regularParameters,
): List<Int> {
  val instance = dispatchReceiverParameter
  val instanceSlot =
    if (instance == null) {
      -1
    } else {
      // Context and extension receivers precede the container in create().
      val owner = instance.type.rawTypeOrNull()
      val position = stored.indexOfFirst {
        it.name == MetroIds.Names.instance && it.type.rawTypeOrNull() == owner
      }
      if (position < 0) {
        create.invalidFactoryParameters("is missing the instance parameter for $callableId")
      }

      position
    }

  val required = mutableMapOf<IrContextualTypeKey, Int>()
  var next = 0
  return buildList {
    if (instance != null) {
      add(instanceSlot)
      required[instance.toFactoryProviderKey(defaultUsesSuspendProvider)] = instanceSlot
    }

    for (parameter in nonDispatchParameters) {
      if (parameter.isAssisted) {
        continue
      }

      if (next == instanceSlot) {
        next++
      }

      val field = stored.getOrNull(next)
      val key = parameter.toFactoryProviderKey(defaultUsesSuspendProvider)
      val shared = required[key]
      if (shared != null && field?.name != parameter.name) {
        add(shared)
        continue
      }

      // A local create() can retain a Kotlin default for a required binding. For binaries,
      // only the producer's metadata tells us which inputs have their own slots.
      val hasDefault =
        if (create.isExternalParent) {
          field?.defaultValue != null
        } else {
          parameter.hasDefault
        }
      if (!hasDefault) {
        required[key] = next
      }

      add(next++)
    }
  }
}
