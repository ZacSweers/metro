// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.intentions.graphs

import com.intellij.modcommand.ModPsiUpdater
import com.intellij.openapi.components.service
import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.idea.hasAnyAnnotation
import dev.zacsweers.metro.idea.index.MetroResolutionService
import dev.zacsweers.metro.idea.index.nonAccessorCallableAnnotations
import dev.zacsweers.metro.idea.intentions.injection.isInjectionSourceFile
import dev.zacsweers.metro.idea.metroIdeState
import dev.zacsweers.metro.idea.model.ContributionEntry
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.analyze
import org.jetbrains.kotlin.analysis.api.renderer.declarations.impl.KaDeclarationRendererForSource
import org.jetbrains.kotlin.analysis.api.symbols.KaCallableSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaClassKind
import org.jetbrains.kotlin.analysis.api.symbols.KaClassLikeSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedClassSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedFunctionSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaPropertySymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaSymbolModality
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.idea.base.codeInsight.ShortenReferencesFacility
import org.jetbrains.kotlin.idea.references.mainReference
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.psi.KtAnnotationEntry
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassBody
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.psi.KtSuperTypeListEntry
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

private const val DEPENDENCY_GRAPH = "dev.zacsweers.metro.DependencyGraph"
private const val DEPENDENCY_GRAPH_FACTORY = "dev.zacsweers.metro.DependencyGraph.Factory"
private const val INCLUDES = "dev.zacsweers.metro.Includes"
private const val FACTORY_NAME = "Factory"
private const val PARAMETER_NAME = "dependencies"

/** The extension annotation to rewrite and the generated interface the conversion includes. */
internal class GraphExtensionConversionTarget(
  val annotation: KtAnnotationEntry,
  val dependenciesId: ClassId,
)

/**
 * Returns the conversion target when [klass] is a source `@GraphExtension` and its generated
 * dependencies interface resolves from the class's module.
 *
 * Only Metro's own annotation qualifies. Custom extension annotations can take other arguments than
 * `@DependencyGraph` does.
 */
internal fun graphExtensionConversionTarget(klass: KtClass): GraphExtensionConversionTarget? {
  if (!klass.isValid) {
    return null
  }

  if (!isInjectionSourceFile(klass.containingKtFile)) {
    return null
  }

  val state = klass.metroIdeState()
  if (!state.isEnabled) {
    return null
  }

  val classId = klass.getClassId()
  if (classId == null) {
    return null
  }

  val dependenciesId = dependenciesInterfaceId(classId)
  val options = state.options
  return analyze(klass) {
    val symbol = klass.symbol as? KaNamedClassSymbol
    if (symbol == null) {
      return@analyze null
    }

    if (symbol.hasAnyAnnotation(options.dependencyGraphAnnotations)) {
      return@analyze null
    }

    val annotation = symbol.annotations.firstOrNull { it.classId == MetroClassIds.graphExtension }
    val entry = annotation?.psi as? KtAnnotationEntry
    if (entry == null) {
      return@analyze null
    }

    val dependencies = findClass(dependenciesId) as? KaNamedClassSymbol
    if (dependencies?.classKind != KaClassKind.INTERFACE) {
      return@analyze null
    }

    GraphExtensionConversionTarget(entry, dependenciesId)
  }
}

/**
 * Names the interface the way the graph dependencies Gradle task does. The extension's simple names
 * are joined, so `AppGraph.ChildGraph` gets `AppGraphChildGraphDependencies` in the same package.
 */
internal fun dependenciesInterfaceId(extensionId: ClassId): ClassId {
  val joinedNames = extensionId.relativeClassName.pathSegments().joinToString("") { it.asString() }
  return ClassId(extensionId.packageFqName, Name.identifier(joinedNames + "Dependencies"))
}

/**
 * Collects every edit from the original PSI. The returned plan only rewrites PSI, so it's safe to
 * apply inside a ModCommand update.
 */
internal fun graphExtensionConversionPlan(extension: KtClass): GraphExtensionConversionPlan? {
  val target = graphExtensionConversionTarget(extension)
  if (target == null) {
    return null
  }

  val extensionId = extension.getClassId()
  if (extensionId == null) {
    return null
  }

  val options = extension.metroIdeState().options
  val factory = analyze(extension) { existingFactory(extension, options) }
  val dependencies = analyze(extension) { dependenciesShape(target.dependenciesId, options) }
  if (dependencies == null) {
    return null
  }

  // Changing an inherited signature would also require changing its base interface.
  if (factory != null && factory.creator == null) {
    return null
  }

  val search = ParentSearch(extension, extensionId, factory, target.dependenciesId, options)
  val parents = search.parentEdits(dependencies) ?: return null
  val newFactory =
    if (factory == null) {
      newFactorySource(extension, extensionId, target.dependenciesId, parents) ?: return null
    } else {
      null
    }

  return GraphExtensionConversionPlan(
    extension = extension,
    extensionAnnotation = target.annotation,
    dependenciesFqName = target.dependenciesId.asSingleFqName().asString(),
    factory = factory,
    newFactory = newFactory,
    parents = parents,
  )
}

/** A nested `@GraphExtension.Factory` and the parts of it the conversion edits. */
internal class ExistingFactory(
  val declaration: KtClassOrObject,
  val annotation: KtAnnotationEntry,
  /** `@ContributesTo` annotations. The parent no longer implements a standalone graph's factory. */
  val contributions: List<KtAnnotationEntry>,
  /** The creator if its signature can be edited in this factory. */
  val creator: KtNamedFunction?,
  val parameterName: String,
)

/** The generated interface's abstract members and whether it's contributed to a scope. */
private class DependenciesShape(val members: Set<MemberSignature>, val isContributed: Boolean)

/** An accessor's name and whether it's a property. Parents match members by both. */
private data class MemberSignature(val name: String, val isProperty: Boolean)

private fun KaSession.existingFactory(extension: KtClass, options: MetroOptions): ExistingFactory? {
  for (nested in extension.declarations) {
    if (nested !is KtClassOrObject) {
      continue
    }

    val symbol = nested.symbol as? KaNamedClassSymbol
    if (symbol == null) {
      continue
    }

    val annotation =
      symbol.annotations.firstOrNull { it.classId in options.graphExtensionFactoryAnnotations }
    val entry = annotation?.psi as? KtAnnotationEntry
    if (entry == null) {
      continue
    }

    val contributions = symbol.annotations.filter { it.classId in options.contributesToAnnotations }
    val sam =
      symbol.memberScope.callables.filterIsInstance<KaNamedFunctionSymbol>().singleOrNull {
        it.modality == KaSymbolModality.ABSTRACT
      }
    val declared = sam?.psi as? KtNamedFunction
    val creator = declared?.takeIf {
      it.containingClassOrObject == nested && !it.hasModifier(KtTokens.OVERRIDE_KEYWORD)
    }
    val usedNames = creator?.valueParameters?.mapNotNull { it.name }.orEmpty().toSet()

    return ExistingFactory(
      declaration = nested,
      annotation = entry,
      contributions = contributions.mapNotNull { it.psi as? KtAnnotationEntry },
      creator = creator,
      parameterName = uniqueName(PARAMETER_NAME, usedNames),
    )
  }

  return null
}

private fun KaSession.dependenciesShape(
  dependenciesId: ClassId,
  options: MetroOptions,
): DependenciesShape? {
  val symbol = findClass(dependenciesId) as? KaNamedClassSymbol
  if (symbol == null) {
    return null
  }

  val members = mutableSetOf<MemberSignature>()
  for (callable in symbol.declaredMemberScope.callables) {
    if (callable.modality != KaSymbolModality.ABSTRACT) {
      continue
    }

    when (callable) {
      is KaPropertySymbol -> members += MemberSignature(callable.name.asString(), isProperty = true)
      is KaNamedFunctionSymbol -> {
        if (callable.valueParameters.isEmpty()) {
          members += MemberSignature(callable.name.asString(), isProperty = false)
        }
      }
      else -> {}
    }
  }

  val isContributed = symbol.hasAnyAnnotation(options.contributesToAnnotations)
  return DependenciesShape(members, isContributed)
}

private fun uniqueName(base: String, usedNames: Set<String>): String {
  if (base !in usedNames) {
    return base
  }

  var suffix = 2
  while ("$base$suffix" in usedNames) {
    suffix++
  }

  return "$base$suffix"
}

/** A parent graph and the edits that make it supply the standalone graph's dependencies. */
internal class ParentGraphEdit(
  val graph: KtClassOrObject,
  /** Accessors that return the extension or its factory, and factory supertype entries. */
  val removals: Set<KtElement>,
  val addsSupertype: Boolean,
  /** Declarations that implement an interface member once the parent has the interface. */
  val overrides: Set<KtCallableDeclaration>,
)

/** Find the parents selected by graph resolution, including merged factories. */
private class ParentSearch(
  private val extension: KtClass,
  extensionId: ClassId,
  factory: ExistingFactory?,
  private val dependenciesId: ClassId,
  options: MetroOptions,
) {
  private val factoryId = factory?.declaration?.getClassId()
  private val targets = setOfNotNull(extensionId, factoryId)
  private val otherRoles = nonAccessorCallableAnnotations(options)

  fun parentEdits(dependencies: DependenciesShape): List<ParentGraphEdit>? {
    val index = extension.project.service<MetroResolutionService>().currentIndex(extension)
    val child = index.graphEntryAt(extension) ?: return null
    val session = index.createResolutionSession()
    // A graph can receive different contributions in different ancestor paths.
    val parents = mutableMapOf<KtClassOrObject, MutableSet<ClassId>>()
    for (context in session.contextsFor(child)) {
      ProgressManager.checkCanceled()
      val parent = context.chain.getOrNull(1) ?: continue
      val graph = parent.pointer.element ?: return null
      if (!isInjectionSourceFile(graph.containingKtFile)) {
        return null
      }
      val query = session.queryContext(context) ?: return null
      val merged = parents.getOrPut(graph) { mutableSetOf() }
      for (contribution in session.graphComposition(query, parent).contributions) {
        if (contribution.kind == ContributionEntry.Kind.GRAPH_INTERFACE) {
          contribution.classId?.let(merged::add)
        }
      }
    }

    return parents.map { (graph, merged) ->
      analyze(graph) { parentEdit(graph, merged, dependencies) } ?: return null
    }
  }

  /**
   * Removing a local creator leaves the graph invalid if a retained supertype still requests it.
   */
  private fun KaSession.hasCreator(type: KaClassType): Boolean {
    val scope = type.scope ?: return false
    return scope.getCallableSignatures().any { signature ->
      val result = signature.returnType.fullyExpandedType as? KaClassType
      val isCreation =
        result?.classId in targets && signature.symbol.modality == KaSymbolModality.ABSTRACT
      isCreation && !signature.symbol.hasAnyAnnotation(otherRoles)
    }
  }

  private fun KaSession.parentEdit(
    graph: KtClassOrObject,
    merged: Set<ClassId>,
    dependencies: DependenciesShape,
  ): ParentGraphEdit? {
    val removals = mutableSetOf<KtElement>()
    var alreadyImplements = false
    for (entry in graph.superTypeListEntries) {
      val type = entry.typeReference?.type?.fullyExpandedType as? KaClassType ?: continue
      when {
        type.classId == factoryId -> removals += entry
        type.classId == dependenciesId -> alreadyImplements = true
        hasCreator(type) -> return null
      }
    }
    for (id in merged) {
      if (id == factoryId) {
        continue
      }
      val type = findClass(id)?.defaultType as? KaClassType ?: return null
      if (hasCreator(type)) {
        return null
      }
    }

    val overrides = mutableSetOf<KtCallableDeclaration>()
    for (declaration in graph.declarations) {
      if (declaration !is KtCallableDeclaration) {
        continue
      }

      val result = declaration.typeReference?.type?.fullyExpandedType as? KaClassType
      val symbol = declaration.symbol
      val returnsTarget = result?.classId in targets && symbol.modality == KaSymbolModality.ABSTRACT
      if (returnsTarget && !symbol.hasAnyAnnotation(otherRoles)) {
        removals += declaration
        continue
      }

      val isOverride = declaration.hasModifier(KtTokens.OVERRIDE_KEYWORD)
      if (isOverride) {
        continue
      }

      val signature = memberSignature(declaration)
      if (signature in dependencies.members) {
        overrides += declaration
      }
    }

    val addsSupertype = !dependencies.isContributed && !alreadyImplements
    return ParentGraphEdit(graph, removals, addsSupertype, overrides)
  }

  private fun memberSignature(declaration: KtCallableDeclaration): MemberSignature? {
    val name = declaration.name
    if (name == null || declaration.receiverTypeReference != null) {
      return null
    }

    return when (declaration) {
      is KtProperty -> MemberSignature(name, isProperty = true)
      is KtNamedFunction -> {
        if (declaration.valueParameters.isEmpty()) {
          MemberSignature(name, isProperty = false)
        } else {
          null
        }
      }
      else -> null
    }
  }
}

/** All parents must agree on the inputs the standalone factory will accept. */
private fun newFactorySource(
  extension: KtClass,
  extensionId: ClassId,
  dependenciesId: ClassId,
  parents: List<ParentGraphEdit>,
): String? {
  val signatures = mutableSetOf<String>()
  val inputTypes = mutableSetOf<ClassId>()
  for (parent in parents) {
    for (member in parent.removals) {
      val function = member as? KtNamedFunction
      val parameters = function?.valueParameters.orEmpty()
      val parameterName = uniqueName(PARAMETER_NAME, parameters.mapNotNull { it.name }.toSet())
      val arguments = mutableListOf("@$INCLUDES $parameterName: ${dependenciesId.asSingleFqName()}")
      // Render in the parent's context before moving the parameters to the extension's file.
      if (function != null) {
        arguments +=
          analyze(function) {
            parameters.map { parameter ->
              collectInputTypes(parameter, inputTypes)
              parameter.symbol.render(KaDeclarationRendererForSource.WITH_QUALIFIED_NAMES)
            }
          }
      }
      val modifier =
        if (function?.hasModifier(KtTokens.SUSPEND_KEYWORD) == true) {
          "suspend "
        } else {
          ""
        }
      signatures += "${modifier}fun create(${arguments.joinToString()})"
    }
  }
  if (signatures.size > 1) {
    return null
  }

  // A parent can see types that the extension's module can't use in its factory.
  val canMoveInputs =
    analyze(extension) {
      val checker =
        createUseSiteVisibilityChecker(extension.containingKtFile.symbol, null, extension)
      inputTypes.all { id ->
        val type = findClass(id) ?: findTypeAlias(id)
        type != null && checker.isVisible(type)
      }
    }
  if (!canMoveInputs) {
    return null
  }

  val signature =
    signatures.singleOrNull()
      ?: "fun create(@$INCLUDES $PARAMETER_NAME: ${dependenciesId.asSingleFqName()})"
  val name = uniqueName(FACTORY_NAME, extension.declarations.mapNotNull { it.name }.toSet())
  return """
    @$DEPENDENCY_GRAPH_FACTORY
    fun interface $name {
      $signature: ${extensionId.asSingleFqName()}
    }
    """
    .trimIndent()
}

/** A moved parameter can name classes in its type, annotations and annotation arguments. */
private fun KaSession.collectInputTypes(parameter: KtParameter, destination: MutableSet<ClassId>) {
  for (reference in parameter.collectDescendantsOfType<KtNameReferenceExpression>()) {
    val id =
      when (val symbol = reference.mainReference.resolveToSymbol()) {
        is KaClassLikeSymbol -> symbol.classId
        is KaCallableSymbol -> symbol.callableId?.classId
        else -> null
      }
    if (id != null) {
      destination += id
    }
  }
}

/**
 * Edits gathered from original PSI. [apply] takes every writable copy before it edits anything, so
 * each copy still matches its original.
 */
internal class GraphExtensionConversionPlan(
  private val extension: KtClass,
  private val extensionAnnotation: KtAnnotationEntry,
  private val dependenciesFqName: String,
  private val factory: ExistingFactory?,
  private val newFactory: String?,
  private val parents: List<ParentGraphEdit>,
) {
  fun apply(updater: ModPsiUpdater) {
    val writableExtension = updater.getWritable(extension)
    val writableAnnotation = updater.getWritable(extensionAnnotation)
    val writableFactory = factory?.writable(updater)
    val writableParents = parents.map { it.writable(updater) }
    val psiFactory = KtPsiFactory(extension.project)

    replaceAnnotationType(writableAnnotation, DEPENDENCY_GRAPH, psiFactory)

    if (writableFactory != null) {
      convertFactory(writableFactory, psiFactory)
    } else if (newFactory != null) {
      val added = writableExtension.addDeclaration(psiFactory.createClass(newFactory))
      ShortenReferencesFacility.getInstance().shorten(added)
    }

    for (parent in writableParents) {
      convertParent(parent, psiFactory)
    }
  }

  private fun convertFactory(factory: ExistingFactory, psiFactory: KtPsiFactory) {
    replaceAnnotationType(factory.annotation, DEPENDENCY_GRAPH_FACTORY, psiFactory)

    for (contribution in factory.contributions) {
      deleteWithWhitespace(contribution, preferTrailing = true)
    }

    val parameters = checkNotNull(factory.creator?.valueParameterList)
    val parameter =
      psiFactory.createParameter("@$INCLUDES ${factory.parameterName}: $dependenciesFqName")
    val first = parameters.parameters.firstOrNull()
    val added =
      if (first == null) {
        parameters.addParameter(parameter)
      } else {
        parameters.addParameterBefore(parameter, first)
      }

    ShortenReferencesFacility.getInstance().shorten(added)
  }

  private fun convertParent(parent: ParentGraphEdit, psiFactory: KtPsiFactory) {
    val graph = parent.graph
    var removedMember = false
    for (removal in parent.removals) {
      if (removal is KtSuperTypeListEntry) {
        graph.removeSuperTypeListEntry(removal)
      } else {
        // A first member's leading whitespace follows the brace, so its trailing run goes instead.
        val previous = (removal.prevSibling as? PsiWhiteSpace)?.prevSibling
        val isFirstMember = previous?.node?.elementType == KtTokens.LBRACE
        deleteWithWhitespace(removal, preferTrailing = isFirstMember)
        removedMember = true
      }
    }

    // An accessor-only parent like `interface AppGraph { val child: ChildGraph }` loses its braces.
    val body = graph.body
    val hasContent = body != null && hasDeclarationsOrComments(body)
    if (removedMember && body != null && !hasContent) {
      deleteWithWhitespace(body, preferTrailing = false)
    }

    if (parent.addsSupertype) {
      val entry = graph.addSuperTypeListEntry(psiFactory.createSuperTypeEntry(dependenciesFqName))
      ShortenReferencesFacility.getInstance().shorten(entry)
    }

    for (declaration in parent.overrides) {
      declaration.addModifier(KtTokens.OVERRIDE_KEYWORD)
    }
  }
}

private fun ExistingFactory.writable(updater: ModPsiUpdater): ExistingFactory {
  return ExistingFactory(
    declaration = updater.getWritable(declaration),
    annotation = updater.getWritable(annotation),
    contributions = contributions.map { updater.getWritable(it) },
    creator = creator?.let { updater.getWritable(it) },
    parameterName = parameterName,
  )
}

private fun ParentGraphEdit.writable(updater: ModPsiUpdater): ParentGraphEdit {
  return ParentGraphEdit(
    graph = updater.getWritable(graph),
    removals = removals.mapTo(mutableSetOf()) { updater.getWritable(it) },
    addsSupertype = addsSupertype,
    overrides = overrides.mapTo(mutableSetOf()) { updater.getWritable(it) },
  )
}

/** Swaps only the annotation's type, so positional and named arguments stay as written. */
private fun replaceAnnotationType(
  annotation: KtAnnotationEntry,
  fqName: String,
  psiFactory: KtPsiFactory,
) {
  val typeReference = annotation.typeReference
  if (typeReference == null) {
    return
  }

  val replaced = typeReference.replace(psiFactory.createType(fqName)) as KtElement
  ShortenReferencesFacility.getInstance().shorten(replaced)
}

/** Comments are leaf nodes, so this walks the whole subtree to find them. */
private fun hasDeclarationsOrComments(body: KtClassBody): Boolean {
  if (body.declarations.isNotEmpty()) {
    return true
  }

  return PsiTreeUtil.findChildOfType(body, PsiComment::class.java) != null
}

/** Deletes [element] with one adjacent whitespace run, so it doesn't leave a blank line. */
private fun deleteWithWhitespace(element: PsiElement, preferTrailing: Boolean) {
  val next = element.nextSibling as? PsiWhiteSpace
  val previous = element.prevSibling as? PsiWhiteSpace
  val whitespace =
    if (preferTrailing) {
      next ?: previous
    } else {
      previous ?: next
    }
  whitespace?.delete()
  element.delete()
}
