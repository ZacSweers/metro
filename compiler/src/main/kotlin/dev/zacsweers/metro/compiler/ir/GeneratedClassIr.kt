// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.CompanionMode
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.asName
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.builders.declarations.addConstructor
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.irAttribute
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.IrTypeProjection
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.makeNotNull
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.addFakeOverrides
import org.jetbrains.kotlin.ir.util.copyTypeParametersFrom
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames
import org.jetbrains.kotlin.types.Variance

context(context: IrMetroContext)
internal fun IrClass.getOrCreateMetadataVisibleHiddenNestedClass(
  name: Name,
  origin: IrDeclarationOrigin,
  kind: ClassKind = ClassKind.CLASS,
  superTypesProvider: IrClass.() -> List<IrType> = { listOf(context.irBuiltIns.anyType) },
  copyTypeParameters: Boolean = true,
  isCompanion: Boolean = false,
): IrClass {
  return nestedClasses.firstOrNull { it.origin == origin && it.name == name }
    ?: createMetadataVisibleHiddenNestedClass(
      name = name,
      origin = origin,
      kind = kind,
      superTypesProvider = superTypesProvider,
      copyTypeParameters = copyTypeParameters,
      isCompanion = isCompanion,
    )
}

context(context: IrMetroContext)
internal fun IrClass.createMetadataVisibleHiddenNestedClass(
  name: Name,
  origin: IrDeclarationOrigin,
  kind: ClassKind = ClassKind.CLASS,
  superTypesProvider: IrClass.() -> List<IrType> = { listOf(context.irBuiltIns.anyType) },
  copyTypeParameters: Boolean = true,
  isCompanion: Boolean = false,
): IrClass {
  val parentClass = this
  return context.irFactory
    .buildClass {
      this.name = name
      this.origin = origin
      this.kind = kind
      this.visibility = DescriptorVisibilities.PUBLIC
      this.modality = Modality.FINAL
      this.isCompanion = isCompanion
    }
    .apply {
      if (copyTypeParameters) {
        typeParameters = copyTypeParametersFrom(parentClass)
      }
      createThisReceiverParameter()
      superTypes += superTypesProvider()
      addDeprecatedHiddenAnnotation()
      parentClass.addChild(this)
      context.metadataDeclarationRegistrarCompat.registerClassAsMetadataVisible(this)
    }
}

/** The factory method whose parameters were copied to this graph's IR-generated constructor. */
internal var IrClass.graphFactoryFunction: IrSimpleFunction? by irAttribute(copyByDefault = false)
  private set

context(context: IrMetroContext)
internal fun IrClass.findGraphFactoryFunction(): IrSimpleFunction? {
  val factory = nestedClasses.singleOrNull {
    it.isAnnotatedWithAny(context.metroSymbols.dependencyGraphFactoryAnnotations)
  }
  return factory?.singleAbstractFunction()
}

context(context: IrMetroContext)
internal fun IrClass.getOrCreateGraphImplClassShell(): IrClass {
  metroGraphOrNull?.let {
    return it
  }

  val nameAllocator = NameAllocator(mode = NameAllocator.Mode.COUNT)
  for (nested in nestedClasses) {
    nameAllocator.reserveName(nested.name.asString())
  }
  val creatorFunction = findGraphFactoryFunction()

  val parentClass = this
  return context.irFactory
    .buildClass {
      name = nameAllocator.newName(MetroIds.Names.Impl.asString()).asName()
      origin = Origins.GraphImplClassDeclaration
      kind = ClassKind.CLASS
      visibility = DescriptorVisibilities.PUBLIC
      modality = Modality.FINAL
    }
    .apply {
      graphFactoryFunction = creatorFunction
      val factorySupertype = parentClass.graphFactorySupertype(creatorFunction)
      if (factorySupertype == null) {
        typeParameters = copyTypeParametersFrom(parentClass)
      }
      createThisReceiverParameter()
      superTypes +=
        factorySupertype ?: parentClass.symbol.typeWith(typeParameters.map { it.defaultType })
      addDeprecatedHiddenAnnotation()
      addMetroImplMarkerAnnotation()
      parentClass.addChild(this)
      context.metadataDeclarationRegistrarCompat.registerClassAsMetadataVisible(this)
      if (primaryConstructor == null) {
        addConstructor {
          // Cross-module creation intrinsics need a callable constructor in NONE mode.
          visibility =
            if (context.options.companionMode == CompanionMode.NONE) {
              DescriptorVisibilities.PUBLIC
            } else {
              DescriptorVisibilities.PRIVATE
            }
          isPrimary = true
          origin = Origins.Default
        }
          .apply {
            creatorFunction?.let {
              for (param in it.regularParameters) {
                addValueParameter(param.name, param.type).apply {
                  replaceAnnotationsCompat(param.annotationsCompat())
                }
              }
            }
            body = generateDefaultConstructorBody()
            context.metadataDeclarationRegistrarCompat.registerConstructorAsMetadataVisible(this)
          }
      }
    }
}

/** Mirrors the FIR graph header when the sole factory fixes all graph type arguments. */
private fun IrClass.graphFactorySupertype(creator: IrSimpleFunction?): IrType? {
  if (typeParameters.isEmpty() || creator == null) {
    return null
  }
  if (creator.typeParameters.isNotEmpty() || creator.parentAsClass.typeParameters.isNotEmpty()) {
    return null
  }
  val returnType = creator.returnType as? IrSimpleType ?: return null
  if (returnType.classOrNull != symbol) {
    return null
  }
  if (!returnType.arguments.all { it is IrTypeProjection && it.variance == Variance.INVARIANT }) {
    return null
  }
  return returnType.makeNotNull()
}

@IgnorableReturnValue
context(context: IrMetroContext)
internal fun IrClass.addMetadataVisibleHiddenCompanionObject(): IrClass {
  return getOrCreateMetadataVisibleHiddenNestedClass(
      name = SpecialNames.DEFAULT_NAME_FOR_COMPANION_OBJECT,
      origin = Origins.Default,
      kind = ClassKind.OBJECT,
      copyTypeParameters = false,
      isCompanion = true,
    )
    .apply {
      if (primaryConstructor == null) {
        addMetadataVisibleDefaultConstructor()
      }
    }
}

context(context: IrMetroContext)
internal fun IrClass.addMetadataVisibleDefaultConstructor() {
  if (primaryConstructor != null) return
  addDefaultConstructor().apply {
    visibility = DescriptorVisibilities.PRIVATE
    context.metadataDeclarationRegistrarCompat.registerConstructorAsMetadataVisible(this)
  }
}

/** Creates the hidden factory header before intrinsics or graph generation need its instance. */
context(context: IrMetroContext)
internal fun IrClass.getOrCreateGraphFactoryImplClassShell(): IrClass {
  nestedClassOrNull(MetroIds.Names.Impl)?.let {
    return it
  }

  val factoryClass = this
  return getOrCreateMetadataVisibleHiddenNestedClass(
      name = MetroIds.Names.Impl,
      origin = Origins.GraphFactoryImplClassDeclaration,
      kind = ClassKind.OBJECT,
      superTypesProvider = { listOf(factoryClass.symbol.defaultType) },
      copyTypeParameters = false,
    )
    .apply {
      addMetroImplMarkerAnnotation()
      addMetadataVisibleDefaultConstructor()
      addFakeOverrides(context.irTypeSystemContext)
    }
}

internal fun IrClass.staticGraphCreator(): IrSimpleFunction = functions.single {
  it.origin == Origins.MetroGraphCreatorsObjectInvokeDeclaration ||
    it.origin == Origins.MetroGraphFactoryCompanionGetter
}

/**
 * Finds this companion's `factory()` getter for [factoryClass]. User-defined getters count too. A
 * `factory` function with parameters or another return type is unrelated.
 */
internal fun IrClass.graphFactoryGetterOrNull(factoryClass: IrClass): IrSimpleFunction? {
  return functions
    .filter { it.name == MetroIds.Names.factory && it.nonDispatchParameters.isEmpty() }
    .singleOrNull { it.returnType.rawTypeOrNull() == factoryClass }
}
