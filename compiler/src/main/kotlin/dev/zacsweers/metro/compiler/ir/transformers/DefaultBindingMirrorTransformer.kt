// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir.transformers

import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.Origins
import dev.zacsweers.metro.compiler.ir.DefaultBindingLookup
import dev.zacsweers.metro.compiler.ir.IrContextualTypeKey
import dev.zacsweers.metro.compiler.ir.IrMetroContext
import dev.zacsweers.metro.compiler.ir.IrScope
import dev.zacsweers.metro.compiler.ir.IrTypeKey
import dev.zacsweers.metro.compiler.ir.addAnnotationCompat
import dev.zacsweers.metro.compiler.ir.deepCopyWithSymbols
import dev.zacsweers.metro.compiler.ir.findAnnotations
import dev.zacsweers.metro.compiler.ir.getOrCreateMetadataVisibleHiddenNestedClass
import dev.zacsweers.metro.compiler.ir.isExternalParent
import dev.zacsweers.metro.compiler.ir.nestedClassOrNull
import dev.zacsweers.metro.compiler.ir.qualifierAnnotation
import dev.zacsweers.metro.compiler.ir.stubExpressionBody
import dev.zacsweers.metro.compiler.ir.trackFunctionCall
import java.util.Optional
import kotlin.jvm.optionals.getOrNull
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.types.removeAnnotations
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.getSimpleFunction
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.name.ClassId

/**
 * Transforms DefaultBindingMirror classes generated in FIR by adding the `defaultBinding()` mirror
 * function whose return type encodes the default binding type from `@DefaultBinding<T>`.
 */
@Inject
@SingleIn(IrScope::class)
@ContributesBinding(IrScope::class, binding<DefaultBindingLookup>())
internal class DefaultBindingMirrorTransformer(context: IrMetroContext) :
  IrMetroContext by context, DefaultBindingLookup {
  private val local = mutableMapOf<IrClass, Pair<IrSimpleFunction, IrTypeKey>>()
  private val external = mutableMapOf<ClassId, Optional<Pair<IrSimpleFunction, IrTypeKey>>>()

  /** Generates the mirror for a `@DefaultBinding` class so downstream compilations can read it. */
  fun visitClass(declaration: IrClass) {
    val annotation = declaration.defaultBindingAnnotation() ?: return
    val mirror = declaration.nestedClassOrNull(MetroIds.Names.DefaultBindingMirrorClass)
    if (mirror != null) {
      local[declaration] =
        mirror.readBinding() ?: generateDefaultBindingFunction(mirror, annotation)
      return
    }

    if (options.generateClassesInIr) {
      val generated =
        declaration.getOrCreateMetadataVisibleHiddenNestedClass(
          name = MetroIds.Names.DefaultBindingMirrorClass,
          origin = Origins.DefaultBindingMirrorClassDeclaration,
          copyTypeParameters = false,
        )
      generated.modality = Modality.ABSTRACT
      local[declaration] = generateDefaultBindingFunction(generated, annotation)
    }
  }

  override fun lookupBinding(declaration: IrDeclarationWithName, clazz: IrClass): IrTypeKey? {
    val entry =
      if (clazz.isExternalParent) {
        external
          .getOrPut(clazz.classIdOrFail) {
            if (clazz.defaultBindingAnnotation() == null) {
              return@getOrPut Optional.empty()
            }

            val mirror = clazz.nestedClassOrNull(MetroIds.Names.DefaultBindingMirrorClass)
            Optional.ofNullable(mirror?.readBinding())
          }
          .getOrNull()
      } else {
        local[clazz]
      }

    val [function, key] = entry ?: return null
    with(metroContext) { trackFunctionCall(declaration, function) }
    return key
  }

  private fun IrClass.defaultBindingAnnotation() =
    findAnnotations(metroSymbols.classIds.defaultBindingAnnotation).singleOrNull()

  private fun IrClass.readBinding(): Pair<IrSimpleFunction, IrTypeKey>? {
    val function =
      getSimpleFunction(MetroIds.Names.defaultBindingFunction.asString())?.owner ?: return null
    return function to IrContextualTypeKey.from(function).typeKey
  }

  private fun generateDefaultBindingFunction(
    mirrorClass: IrClass,
    defaultBindingAnnotation: IrConstructorCall,
  ): Pair<IrSimpleFunction, IrTypeKey> {
    val bindingType = defaultBindingAnnotation.typeArguments.single()!! // Checked in FIR

    // Copy qualifier annotation from the type arg or the @DefaultBinding-annotated class
    val qualifier =
      with(metroContext) {
        bindingType.qualifierAnnotation() ?: mirrorClass.parentAsClass.qualifierAnnotation()
      }
    // Remove the qualifier if present here
    val finalType = bindingType.removeAnnotations { anno: IrConstructorCall ->
      anno == qualifier?.ir
    }

    // Generate the defaultBinding() function in the mirror class
    val function =
      mirrorClass
        .addFunction(
          MetroIds.Names.defaultBindingFunction.asString(),
          returnType = finalType,
          origin = Origins.Default,
        )
        .apply {
          body = stubExpressionBody()
          qualifier?.let { addAnnotationCompat(it.ir.deepCopyWithSymbols()) }
          // Register as metadata visible
          metadataDeclarationRegistrarCompat.registerFunctionAsMetadataVisible(this)
        }
    return function to IrTypeKey(finalType, qualifier)
  }
}
