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
import dev.zacsweers.metro.compiler.graph.reporting.GraphExtensionType
import dev.zacsweers.metro.idea.hasAnyAnnotation
import dev.zacsweers.metro.idea.index.MetroResolutionService
import dev.zacsweers.metro.idea.index.bindingContextParameters
import dev.zacsweers.metro.idea.index.typeKey
import dev.zacsweers.metro.idea.intentions.injection.isInjectionSourceFile
import dev.zacsweers.metro.idea.metroIdeState
import dev.zacsweers.metro.idea.model.ContributionEntry
import dev.zacsweers.metro.idea.model.KaTypeKey
import dev.zacsweers.metro.idea.qualifierAnnotation
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.analyze
import org.jetbrains.kotlin.analysis.api.components.createUseSiteVisibilityChecker
import org.jetbrains.kotlin.analysis.api.renderer.declarations.impl.KaDeclarationRendererForSource
import org.jetbrains.kotlin.analysis.api.symbols.KaCallableSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaClassKind
import org.jetbrains.kotlin.analysis.api.symbols.KaClassLikeSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedClassSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedFunctionSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaPropertySymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaSymbolModality
import org.jetbrains.kotlin.analysis.api.symbols.KaSymbolVisibility
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.idea.base.codeInsight.ShortenReferencesFacility
import org.jetbrains.kotlin.idea.references.mainReference
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.render
import org.jetbrains.kotlin.psi.KtAnnotationEntry
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassBody
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.psi.KtSuperTypeListEntry
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject

private val DEPENDENCY_GRAPH = MetroClassIds.dependencyGraph.asFqNameString()
private val DEPENDENCY_GRAPH_FACTORY = MetroClassIds.dependencyGraphFactory.asFqNameString()
private val INCLUDES = MetroClassIds.includes.asFqNameString()
private const val FACTORY_NAME = "Factory"
private const val PARAMETER_NAME = "dependencies"

/** The declarations needed for the conversion, collected in one analysis of the extension. */
private class ConversionTarget(
  val annotation: KtAnnotationEntry,
  val factory: ExistingFactory?,
  val dependencies: DependenciesInterface,
)

/**
 * Collects every edit from the original PSI. The returned plan only rewrites PSI, so it's safe to
 * apply inside a ModCommand update.
 */
internal fun graphExtensionConversionPlan(extension: KtClass): GraphExtensionConversionPlan? {
  if (!extension.isValid || !isInjectionSourceFile(extension.containingKtFile)) {
    return null
  }

  // A standalone factory needs concrete arguments for a generic graph.
  if (extension.typeParameters.isNotEmpty()) {
    return null
  }

  val state = extension.metroIdeState()
  if (!state.isEnabled) {
    return null
  }

  val extensionId = extension.getClassId() ?: return null
  val options = state.options
  val target =
    analyze(extension) {
      val symbol = extension.symbol as? KaNamedClassSymbol ?: return@analyze null
      if (symbol.hasAnyAnnotation(options.dependencyGraphAnnotations)) {
        return@analyze null
      }

      // Custom extension annotations can take arguments that @DependencyGraph doesn't accept.
      val annotation = symbol.annotations.firstOrNull { it.classId == MetroClassIds.graphExtension }
      val entry = annotation?.psi as? KtAnnotationEntry ?: return@analyze null
      val dependencies = dependenciesInterface(extensionId, options) ?: return@analyze null
      val factory = existingFactory(extension, options)
      if (factory != null) {
        // We can't change an inherited signature or move custom arguments to
        // @DependencyGraph.Factory.
        if (factory.creator == null || factory.annotation.valueArguments.isNotEmpty()) {
          return@analyze null
        }
      }

      ConversionTarget(entry, factory, dependencies)
    } ?: return null

  val search = ParentSearch(extension, extensionId, target, options)
  val parents = search.parentEdits() ?: return null
  val dependenciesName = target.dependencies.id.sourceName()
  val newFactory =
    if (target.factory == null) {
      newFactorySource(extension, extensionId, dependenciesName, parents) ?: return null
    } else {
      null
    }

  return GraphExtensionConversionPlan(
    extension = extension,
    extensionAnnotation = target.annotation,
    dependenciesFqName = dependenciesName,
    factory = target.factory,
    newFactory = newFactory,
    parents = parents,
  )
}

private fun ClassId.sourceName(): String {
  return asSingleFqName().pathSegments().joinToString(".") { it.render() }
}

/** A nested `@GraphExtension.Factory` and the parts of it the conversion edits. */
internal class ExistingFactory(
  val classId: ClassId?,
  val annotation: KtAnnotationEntry,
  /** `@ContributesTo` annotations. The parent no longer implements a standalone graph's factory. */
  val contributions: List<KtAnnotationEntry>,
  /** The creator if its signature can be edited in this factory. */
  val creator: KtNamedFunction?,
  val parameterName: String,
)

/** The generated interface and its abstract members. */
private class DependenciesInterface(
  val id: ClassId,
  val members: Map<MemberSignature, KaTypeKey>,
)

/** Match only accessors that can override the generated member. */
private data class MemberSignature(val name: Name, val isProperty: Boolean, val isSuspend: Boolean)

private fun KaCallableSymbol.memberSignature(): MemberSignature? {
  if (receiverParameter != null || bindingContextParameters().isNotEmpty()) {
    return null
  }

  return when (this) {
    is KaPropertySymbol -> MemberSignature(name, isProperty = true, isSuspend = false)
    is KaNamedFunctionSymbol -> {
      if (valueParameters.isNotEmpty() || typeParameters.isNotEmpty()) {
        return null
      }

      MemberSignature(name, isProperty = false, isSuspend = isSuspend)
    }

    else -> null
  }
}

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
      classId = symbol.classId,
      annotation = entry,
      contributions = contributions.mapNotNull { it.psi as? KtAnnotationEntry },
      creator = creator,
      parameterName = uniqueName(PARAMETER_NAME, usedNames),
    )
  }

  return null
}

private fun KaSession.dependenciesInterface(
  extensionId: ClassId,
  options: MetroOptions,
): DependenciesInterface? {
  val extension = GraphExtensionType(extensionId.asString())
  val id = ClassId(extensionId.packageFqName, Name.identifier(extension.interfaceName))
  val symbol = findClass(id) as? KaNamedClassSymbol
  if (symbol?.classKind != KaClassKind.INTERFACE) {
    return null
  }

  // Group.Child and GroupChild both generate GroupChildDependencies.
  val declaration = symbol.psi as? KtClass ?: return null
  if (declaration.docComment?.text?.contains(extension.interfaceOrigin) != true) {
    return null
  }

  val members = mutableMapOf<MemberSignature, KaTypeKey>()
  for (callable in symbol.declaredMemberScope.callables) {
    if (callable.modality != KaSymbolModality.ABSTRACT) {
      continue
    }

    val signature = callable.memberSignature() ?: return null
    members[signature] = typeKey(callable.returnType, qualifierAnnotation(callable, options))
  }

  return DependenciesInterface(id, members)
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
  target: ConversionTarget,
  private val options: MetroOptions,
) {
  private val dependencies = target.dependencies
  private val factoryId = target.factory?.classId
  private val targets = setOfNotNull(extensionId, factoryId)
  private val otherRoles = options.bindingCallableAnnotations

  fun parentEdits(): List<ParentGraphEdit>? {
    val index = extension.project.service<MetroResolutionService>().currentIndex(extension)
    val child = index.graphEntryAt(extension) ?: return null
    val session = index.createResolutionSession()
    val parents = mutableMapOf<KtClassOrObject, MutableSet<ClassId>>()

    for (context in session.contextsFor(child)) {
      ProgressManager.checkCanceled()
      val parent = context.chain.getOrNull(1) ?: continue
      val graph = parent.pointer.element ?: return null
      if (!isInjectionSourceFile(graph.containingKtFile)) {
        return null
      }

      val query = session.queryContext(context) ?: return null
      val merged = mutableSetOf<ClassId>()

      for (contribution in session.graphComposition(query, parent).contributions) {
        if (contribution.kind == ContributionEntry.Kind.GRAPH_INTERFACE) {
          contribution.classId?.let(merged::add)
        }
      }

      // A shared parent needs the same supertype edit on every path.
      val previous = parents.putIfAbsent(graph, merged) ?: continue
      if (previous.contains(dependencies.id) != merged.contains(dependencies.id)) {
        return null
      }

      previous.addAll(merged)
    }

    return parents.map { [graph, merged] ->
      analyze(graph) { parentEdit(graph, merged) } ?: return null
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
  ): ParentGraphEdit? {
    val dependencyInterface = findClass(dependencies.id) ?: return null
    val checker = createUseSiteVisibilityChecker(graph.containingKtFile.symbol, null, graph)
    if (!checker.isVisible(dependencyInterface)) {
      return null
    }

    val removals = mutableSetOf<KtElement>()
    var alreadyImplements = dependencies.id in merged

    for (entry in graph.superTypeListEntries) {
      val type = entry.typeReference?.type?.fullyExpandedType as? KaClassType ?: continue
      when {
        type.classId == factoryId -> removals += entry
        type.classId == dependencies.id -> alreadyImplements = true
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
      val symbol = declaration.symbol as? KaCallableSymbol ?: continue
      val returnsTarget = result?.classId in targets && symbol.modality == KaSymbolModality.ABSTRACT
      if (returnsTarget && !symbol.hasAnyAnnotation(otherRoles)) {
        removals += declaration
        continue
      }

      val signature = symbol.memberSignature() ?: continue
      val dependency = dependencies.members[signature] ?: continue

      // Calling a provider directly would bypass the graph's scope.
      if (symbol.hasAnyAnnotation(otherRoles) || symbol.visibility != KaSymbolVisibility.PUBLIC) {
        return null
      }

      val key = typeKey(symbol.returnType, qualifierAnnotation(symbol, options))
      if (key != dependency) {
        return null
      }

      if (!declaration.hasModifier(KtTokens.OVERRIDE_KEYWORD)) {
        overrides += declaration
      }
    }

    return ParentGraphEdit(
      graph,
      removals,
      addsSupertype = !alreadyImplements,
      overrides = overrides,
    )
  }
}

/** All parents must agree on the inputs the standalone factory will accept. */
private fun newFactorySource(
  extension: KtClass,
  extensionId: ClassId,
  dependenciesName: String,
  parents: List<ParentGraphEdit>,
): String? {
  val signatures = mutableSetOf<String>()
  val inputTypes = mutableSetOf<ClassId>()
  for (parent in parents) {
    for (member in parent.removals) {
      val function = member as? KtNamedFunction
      val parameters = function?.valueParameters.orEmpty()
      val parameterName = uniqueName(PARAMETER_NAME, parameters.mapNotNull { it.name }.toSet())
      val arguments = mutableListOf("@$INCLUDES $parameterName: $dependenciesName")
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
    signatures.singleOrNull() ?: "fun create(@$INCLUDES $PARAMETER_NAME: $dependenciesName)"
  val name = uniqueName(FACTORY_NAME, extension.declarations.mapNotNull { it.name }.toSet())
  return """
    @$DEPENDENCY_GRAPH_FACTORY
    fun interface $name {
      $signature: ${extensionId.sourceName()}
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
    classId = classId,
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
