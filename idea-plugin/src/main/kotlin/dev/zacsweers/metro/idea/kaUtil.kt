// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import com.intellij.psi.JavaPsiFacade
import com.intellij.psi.PsiAnnotation
import com.intellij.psi.PsiAnnotationMemberValue
import com.intellij.psi.PsiAnnotationMethod
import com.intellij.psi.PsiArrayInitializerMemberValue
import com.intellij.psi.PsiArrayType
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiClassObjectAccessExpression
import com.intellij.psi.PsiClassType
import com.intellij.psi.PsiEnumConstant
import com.intellij.psi.PsiPrimitiveType
import com.intellij.psi.PsiReferenceExpression
import com.intellij.psi.PsiType
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.idea.index.typeSnapshot
import dev.zacsweers.metro.idea.model.KaAnnotationSnapshot
import dev.zacsweers.metro.idea.model.KaAnnotationValueSnapshot
import org.jetbrains.kotlin.analysis.api.KaExperimentalApi
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotated
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotation
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotationValue
import org.jetbrains.kotlin.analysis.api.symbols.KaPropertySymbol
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.builtins.jvm.JavaToKotlinClassMap
import org.jetbrains.kotlin.idea.base.psi.classIdIfNonLocal
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.StandardClassIds
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.types.Variance
import org.jetbrains.uast.UAnnotation
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UClassLiteralExpression
import org.jetbrains.uast.UExpression
import org.jetbrains.uast.UReferenceExpression
import org.jetbrains.uast.toUElement

internal fun KaAnnotated.hasAnyAnnotation(classIds: Set<ClassId>): Boolean {
  return annotations.any { it.classId in classIds }
}

/** Converts a resolved [KaAnnotation] to its session-free structured snapshot. */
@OptIn(KaExperimentalApi::class)
internal fun KaSession.toKaAnnotationSnapshot(
  annotation: KaAnnotation,
  expandingDefaults: Set<KtExpression> = emptySet(),
): KaAnnotationSnapshot? {
  val classId = annotation.classId ?: return null
  val explicitArguments = annotation.arguments.associateBy { it.name }
  val constructorParameters = annotation.constructorSymbol?.valueParameters.orEmpty()
  if (constructorParameters.isEmpty()) {
    return KaAnnotationSnapshot(
      classId,
      explicitArguments.toSortedMap(compareBy { it.asString() }).map { (name, value) ->
        name to toValueSnapshot(value.expression, expandingDefaults)
      },
      isPositional = false,
    )
  }

  // Default arguments share fallback lookups for this snapshot. Explicit arguments skip them.
  var uAnnotation: UAnnotation? = null
  var didResolveUAnnotation = false
  var resolvedClass: PsiClass? = null
  var didResolveClass = false
  val snapshots = mutableListOf<Pair<Name, KaAnnotationValueSnapshot>>()
  for (parameter in constructorParameters) {
    val explicit = explicitArguments[parameter.name]
    if (explicit != null) {
      snapshots += parameter.name to toValueSnapshot(explicit.expression, expandingDefaults)
      continue
    }

    if (!parameter.hasDefaultValue) {
      snapshots += parameter.name to KaAnnotationValueSnapshot.Absent
      continue
    }

    // Reading Kotlin defaults as arguments keeps nested calls and their constructor order.
    val kotlinDefault = (parameter.psi as? KtParameter)?.defaultValue
    // Incomplete source can refer back to a default we're already expanding.
    if (kotlinDefault != null && kotlinDefault in expandingDefaults) {
      snapshots += parameter.name to KaAnnotationValueSnapshot.Unsupported
      continue
    }

    val kotlinValue =
      kotlinDefault?.evaluateAsAnnotationValue()?.let {
        toValueSnapshot(it, expandingDefaults + kotlinDefault)
      }
    if (kotlinValue != null && kotlinValue != KaAnnotationValueSnapshot.Unsupported) {
      snapshots += parameter.name to kotlinValue
      continue
    }

    val kotlinSnapshot = kotlinDefault?.toUElement(UExpression::class.java)?.toValueSnapshot()
    if (kotlinSnapshot != null) {
      snapshots += parameter.name to kotlinSnapshot
      continue
    }

    if (!didResolveUAnnotation) {
      uAnnotation = annotation.psi?.toUElement(UAnnotation::class.java)
      didResolveUAnnotation = true
    }
    val uastDefault = uAnnotation?.findAttributeValue(parameter.name.asString())
    val uastSnapshot = uastDefault?.toValueSnapshot()
    if (uastSnapshot != null) {
      snapshots += parameter.name to uastSnapshot
      continue
    }

    if (!didResolveClass) {
      resolvedClass = findJavaAnnotationClass(classId)
      didResolveClass = true
    }
    val javaDefault =
      resolvedClass
        ?.findMethodsByName(parameter.name.asString(), false)
        ?.filterIsInstance<PsiAnnotationMethod>()
        ?.firstOrNull()
        ?.defaultValue
    snapshots +=
      parameter.name to (javaDefault?.toValueSnapshot() ?: KaAnnotationValueSnapshot.Absent)
  }
  return KaAnnotationSnapshot(classId, snapshots)
}

/** A sibling module can declare the same annotation with different defaults. */
@OptIn(KaExperimentalApi::class)
internal fun KaSession.findJavaAnnotationClass(classId: ClassId): PsiClass? =
  JavaPsiFacade.getInstance(useSiteModule.project)
    .findClass(classId.asFqNameString(), analysisScope)

private fun KaSession.toValueSnapshot(
  annotationValue: KaAnnotationValue,
  expandingDefaults: Set<KtExpression>,
): KaAnnotationValueSnapshot {
  return when (annotationValue) {
    is KaAnnotationValue.ConstantValue ->
      KaAnnotationValueSnapshot.Literal(annotationValue.value.value)
    is KaAnnotationValue.EnumEntryValue ->
      KaAnnotationValueSnapshot.EnumEntry(annotationValue.callableId)
    is KaAnnotationValue.ClassLiteralValue -> {
      // Binary annotations can omit the class ID even when the type is available.
      val type = annotationValue.type.fullyExpandedType as? KaClassType
      if (type?.classId == StandardClassIds.Array) {
        KaAnnotationValueSnapshot.KClassRef(type.classId, typeSnapshot(type))
      } else {
        KaAnnotationValueSnapshot.KClassRef(annotationValue.classId ?: type?.classId)
      }
    }

    is KaAnnotationValue.ArrayValue ->
      KaAnnotationValueSnapshot.Array(
        annotationValue.values.map { toValueSnapshot(it, expandingDefaults) },
      )
    is KaAnnotationValue.NestedAnnotationValue ->
      toKaAnnotationSnapshot(annotationValue.annotation, expandingDefaults)?.let {
        KaAnnotationValueSnapshot.Nested(it)
      } ?: KaAnnotationValueSnapshot.Unsupported
    else -> KaAnnotationValueSnapshot.Unsupported
  }
}

context(session: KaSession)
private fun UExpression.toValueSnapshot(): KaAnnotationValueSnapshot? {
  val javaValue = (sourcePsi as? PsiAnnotationMemberValue)?.toValueSnapshot()
  if (javaValue != null) {
    return javaValue
  }

  if (this is UClassLiteralExpression) {
    return type?.classLiteral()
  }

  if (this is UReferenceExpression) {
    val target = resolve()
    if (target is PsiEnumConstant) {
      return target.enumEntry()
    }
  }

  if (this is UCallExpression && returnType is PsiArrayType) {
    // An incomplete array can't match an explicit argument with fewer elements.
    val values = valueArguments.map { it.toValueSnapshot() ?: return null }
    return KaAnnotationValueSnapshot.Array(values)
  }

  val value = evaluate() ?: return null
  return KaAnnotationValueSnapshot.Literal(value)
}

context(session: KaSession)
private fun PsiAnnotationMemberValue.toValueSnapshot(
  enclosingAnnotations: Set<PsiAnnotation> = emptySet(),
): KaAnnotationValueSnapshot? {
  return when (this) {
    is PsiArrayInitializerMemberValue ->
      KaAnnotationValueSnapshot.Array(
        initializers.map { it.toValueSnapshot(enclosingAnnotations) ?: return null },
      )
    is PsiClassObjectAccessExpression -> operand.type.classLiteral()
    is PsiAnnotation -> {
      // A cyclic Java default revisits the same PSI node.
      if (this in enclosingAnnotations) {
        return KaAnnotationValueSnapshot.Unsupported
      }

      val annotationType = resolveAnnotationType() ?: return null
      val classId = annotationType.classIdIfNonLocal ?: return null

      // Read in declaration order and include omitted members of nested annotations.
      val nestedPath = enclosingAnnotations + this
      val values =
        annotationType.methods.filterIsInstance<PsiAnnotationMethod>().map { method ->
          val argument = findAttributeValue(method.name) ?: return null
          val value = argument.toValueSnapshot(nestedPath) ?: return null
          Name.identifier(method.name) to value
        }

      KaAnnotationValueSnapshot.Nested(KaAnnotationSnapshot(classId, values))
    }

    else -> {
      // An enum key must retain its declaring class.
      val target = (this as? PsiReferenceExpression)?.resolve()
      if (target is PsiEnumConstant) {
        return target.enumEntry()
      }

      val value =
        JavaPsiFacade.getInstance(project).constantEvaluationHelper.computeConstantExpression(this)
      value?.let(KaAnnotationValueSnapshot::Literal)
    }
  }
}

/** Java's `int[][]` is `Array<IntArray>`. The specialized class takes one dimension. */
context(session: KaSession)
private fun PsiType.classLiteral(): KaAnnotationValueSnapshot.KClassRef? {
  var dimensions = arrayDimensions
  val id =
    when (val element = deepComponentType) {
      is PsiClassType -> {
        // Preserve the enclosing class of nested declarations.
        val javaId = element.resolve()?.classIdIfNonLocal ?: return null
        JavaToKotlinClassMap.mapJavaToKotlin(javaId.asSingleFqName()) ?: javaId
      }

      is PsiPrimitiveType -> {
        val boxed = element.boxedTypeName ?: return null
        val primitive = JavaToKotlinClassMap.mapJavaToKotlin(FqName(boxed)) ?: return null
        if (dimensions == 0) {
          return KaAnnotationValueSnapshot.KClassRef(primitive)
        }

        dimensions--
        StandardClassIds.primitiveArrayTypeByElementType[primitive] ?: return null
      }

      else -> return null
    }

  if (dimensions == 0) {
    return KaAnnotationValueSnapshot.KClassRef(id)
  }

  // Build the same array type that an explicit Kotlin class literal supplies.
  var type = session.typeCreator.classType(id) {}
  repeat(dimensions) {
    val component = session.typeCreator.typeProjection(Variance.INVARIANT, type)
    type = session.typeCreator.classType(StandardClassIds.Array) { typeArgument(component) }
  }

  return KaAnnotationValueSnapshot.KClassRef(StandardClassIds.Array, session.typeSnapshot(type))
}

/** The containing class distinguishes a nested enum from a package with the same name. */
private fun PsiEnumConstant.enumEntry(): KaAnnotationValueSnapshot.EnumEntry? {
  val owner = containingClass?.classIdIfNonLocal ?: return null
  return KaAnnotationValueSnapshot.EnumEntry(CallableId(owner, Name.identifier(name)))
}

/** Read property sites in the same order as IR. */
internal inline fun KaAnnotated.forEachBindingAnnotation(action: (KaAnnotation) -> Unit) {
  annotations.forEach(action)
  if (this is KaPropertySymbol) {
    getter?.annotations?.forEach(action)
    setter?.annotations?.forEach(action)
    backingFieldSymbol?.annotations?.forEach(action)
  }
}

/** Finds the first annotation whose class is meta-annotated with any of [metaAnnotations]. */
internal fun KaSession.findMetaAnnotated(
  annotated: KaAnnotated,
  metaAnnotations: Set<ClassId>,
): KaAnnotationSnapshot? = findAllMetaAnnotated(annotated, metaAnnotations).firstOrNull()

/** Finds all annotations whose classes are meta-annotated with any of [metaAnnotations]. */
internal fun KaSession.findAllMetaAnnotated(
  annotated: KaAnnotated,
  metaAnnotations: Set<ClassId>,
): List<KaAnnotationSnapshot> {
  return buildList {
    annotated.forEachBindingAnnotation { annotation ->
      val classId = annotation.classId ?: return@forEachBindingAnnotation
      val annotationClass = findClass(classId) ?: return@forEachBindingAnnotation
      if (annotationClass.annotations.any { it.classId in metaAnnotations }) {
        toKaAnnotationSnapshot(annotation)?.let(::add)
      }
    }
  }
}

/**
 * A property's own qualifier takes precedence over qualifiers on its accessors or backing field.
 */
internal fun KaSession.qualifierAnnotation(
  annotated: KaAnnotated,
  options: MetroOptions,
): KaAnnotationSnapshot? = findMetaAnnotated(annotated, options.qualifierAnnotations)

/** Finds the first scope annotation (an annotation meta-annotated with `@Scope`). */
internal fun KaSession.scopeAnnotation(
  annotated: KaAnnotated,
  options: MetroOptions,
): KaAnnotationSnapshot? = findMetaAnnotated(annotated, options.scopeAnnotations)

/** Finds all scope annotations (annotations meta-annotated with `@Scope`). */
internal fun KaSession.scopeAnnotations(
  annotated: KaAnnotated,
  options: MetroOptions,
): List<KaAnnotationSnapshot> = findAllMetaAnnotated(annotated, options.scopeAnnotations)

/**
 * The `@SingleIn(scope)` implicitly conveyed by a graph annotation's aggregation [scopeClassId].
 */
internal fun implicitSingleInAnnotation(scopeClassId: ClassId): KaAnnotationSnapshot {
  return KaAnnotationSnapshot(
    MetroClassIds.singleIn,
    listOf(Name.identifier("scope") to KaAnnotationValueSnapshot.KClassRef(scopeClassId)),
  )
}

/** Extracts `scope`/`additionalScopes` class-literal arguments. */
internal fun annotationScopeKeys(annotation: KaAnnotation): Set<ClassId> {
  val result = mutableSetOf<ClassId>()
  for (argument in annotation.arguments) {
    when (argument.name.asString()) {
      "scope" -> classLiteralClassId(argument.expression)?.let(result::add)
      "additionalScopes",
      "scopes" -> {
        val values = (argument.expression as? KaAnnotationValue.ArrayValue)?.values.orEmpty()
        values.forEach { value -> classLiteralClassId(value)?.let(result::add) }
      }
    }
  }
  return result
}

internal fun classLiteralClassId(value: KaAnnotationValue): ClassId? {
  val classLiteral = value as? KaAnnotationValue.ClassLiteralValue ?: return null
  // classId may be unpopulated for binary-deserialized values; the type still carries it
  return classLiteral.classId ?: (classLiteral.type as? KaClassType)?.classId
}
