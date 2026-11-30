// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.intentions.graphs

import com.intellij.modcommand.ModPsiUpdater
import com.intellij.openapi.components.service
import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.PsiTreeUtil
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.idea.annotationScopeKeys
import dev.zacsweers.metro.idea.hasAnyAnnotation
import dev.zacsweers.metro.idea.index.MetroResolutionService
import dev.zacsweers.metro.idea.intentions.injection.isInjectionSourceFile
import dev.zacsweers.metro.idea.metroIdeState
import dev.zacsweers.metro.idea.model.KaGraphDeclaration
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.analyze
import org.jetbrains.kotlin.analysis.api.symbols.KaClassKind
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedClassSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedFunctionSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaPropertySymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaSymbolModality
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.idea.base.codeInsight.ShortenReferencesFacility
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.psi.KtAnnotationEntry
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassBody
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtNullableType
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.KtSuperTypeListEntry
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.KtUserType
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType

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

  val hasFactoryName = extension.declarations.any { it.name == FACTORY_NAME }
  val newFactoryName =
    if (factory == null && !hasFactoryName) {
      FACTORY_NAME
    } else {
      null
    }

  val search = ParentSearch(extension, extensionId, factory, target.dependenciesId, options)
  return GraphExtensionConversionPlan(
    extension = extension,
    extensionAnnotation = target.annotation,
    extensionFqName = extensionId.asSingleFqName().asString(),
    dependenciesFqName = target.dependenciesId.asSingleFqName().asString(),
    factory = factory,
    newFactoryName = newFactoryName,
    parents = search.parentEdits(dependencies),
  )
}

/** A nested `@GraphExtension.Factory` and the parts of it the conversion edits. */
internal class ExistingFactory(
  val declaration: KtClassOrObject,
  val annotation: KtAnnotationEntry,
  /** `@ContributesTo` annotations. The parent no longer implements a standalone graph's factory. */
  val contributions: List<KtAnnotationEntry>,
  val contributedScopes: Set<ClassId>,
  /** The single abstract creator function. It's null when there isn't exactly one. */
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
    val creators =
      nested.declarations.filterIsInstance<KtNamedFunction>().filter { function ->
        function.symbol.modality == KaSymbolModality.ABSTRACT
      }
    val creator = creators.singleOrNull()
    val usedNames = creator?.valueParameters?.mapNotNull { it.name }.orEmpty().toSet()

    return ExistingFactory(
      declaration = nested,
      annotation = entry,
      contributions = contributions.mapNotNull { it.psi as? KtAnnotationEntry },
      contributedScopes = contributions.flatMapTo(mutableSetOf()) { annotationScopeKeys(it) },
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

/** A reference to the extension or its factory in a parent graph's declaration. */
private class CreationSite(
  val graph: KtClassOrObject,
  val typeReference: KtTypeReference,
  val removal: KtElement,
)

/**
 * Finds the graphs that create the extension.
 *
 * A graph creates it through an abstract accessor of the extension or factory type, or through a
 * factory supertype. A contributed factory reaches graphs that aggregate its scope. Those graphs
 * come from the cached binding index, so they're missing when the index isn't built yet.
 */
private class ParentSearch(
  private val extension: KtClass,
  private val extensionId: ClassId,
  private val factory: ExistingFactory?,
  private val dependenciesId: ClassId,
  private val options: MetroOptions,
) {
  private val graphAnnotations =
    options.dependencyGraphAnnotations + options.graphExtensionAnnotations

  fun parentEdits(dependencies: DependenciesShape): List<ParentGraphEdit> {
    val removalsByGraph = mutableMapOf<KtClassOrObject, MutableSet<KtElement>>()
    val factoryDeclaration = factory?.declaration
    val factoryId = factoryDeclaration?.getClassId()

    // Extension references find direct accessors, and factory references find the rest.
    val targets = mutableMapOf<KtClassOrObject, ClassId>(extension to extensionId)
    if (factoryDeclaration != null && factoryId != null) {
      targets[factoryDeclaration] = factoryId
    }

    val searchScope = GlobalSearchScope.projectScope(extension.project)
    for ((target, targetId) in targets) {
      for (reference in ReferencesSearch.search(target, searchScope).findAll()) {
        ProgressManager.checkCanceled()
        val site = creationSite(reference.element)
        if (site == null) {
          continue
        }

        if (!isCreation(site, targetId)) {
          continue
        }

        removalsByGraph.getOrPut(site.graph) { mutableSetOf() } += site.removal
      }
    }

    val graphs = mutableSetOf<KtClassOrObject>()
    graphs += removalsByGraph.keys
    if (factoryId != null) {
      graphs += contributedFactoryParents(factoryId)
    }

    return graphs.map { graph ->
      val removals = removalsByGraph[graph].orEmpty()
      parentEdit(graph, removals, dependencies)
    }
  }

  /** Accepts a reference that's the whole type of a member's return or of a supertype entry. */
  private fun creationSite(element: PsiElement): CreationSite? {
    if (element !is KtSimpleNameExpression) {
      return null
    }

    val typeReference = PsiTreeUtil.getParentOfType(element, KtTypeReference::class.java)
    if (typeReference == null) {
      return null
    }

    // A qualifier like `ChildGraph` in `ChildGraph.Factory` names a different type.
    val typeElement = typeReference.typeElement
    val userType = (typeElement as? KtNullableType)?.innerType ?: typeElement
    val isWholeType = (userType as? KtUserType)?.referenceExpression == element
    if (!isWholeType) {
      return null
    }

    return when (val owner = typeReference.parent) {
      is KtSuperTypeListEntry -> {
        val graph = owner.getStrictParentOfType<KtClassOrObject>()
        graph?.let { CreationSite(it, typeReference, owner) }
      }
      is KtProperty -> memberSite(owner, typeReference)
      is KtNamedFunction -> memberSite(owner, typeReference)
      else -> null
    }
  }

  private fun memberSite(
    member: KtCallableDeclaration,
    typeReference: KtTypeReference,
  ): CreationSite? {
    if (member.typeReference != typeReference) {
      return null
    }

    val graph = member.containingClassOrObject
    if (graph == null) {
      return null
    }

    return CreationSite(graph, typeReference, member)
  }

  private fun isCreation(site: CreationSite, targetId: ClassId): Boolean {
    if (site.graph == extension) {
      return false
    }

    if (!isInjectionSourceFile(site.graph.containingKtFile)) {
      return false
    }

    return analyze(site.graph) {
      val graphSymbol = site.graph.symbol as? KaNamedClassSymbol
      val isGraph = graphSymbol != null && graphSymbol.hasAnyAnnotation(graphAnnotations)
      if (!isGraph) {
        return@analyze false
      }

      val resolvedId = (site.typeReference.type as? KaClassType)?.classId
      if (resolvedId != targetId) {
        return@analyze false
      }

      // Members with bodies don't ask the parent to create the extension.
      val member = site.removal as? KtCallableDeclaration
      member == null || member.symbol.modality == KaSymbolModality.ABSTRACT
    }
  }

  /** Graphs whose aggregation scopes merge the contributed factory. */
  private fun contributedFactoryParents(factoryId: ClassId): List<KtClassOrObject> {
    val scopes = factory?.contributedScopes.orEmpty()
    if (scopes.isEmpty()) {
      return emptyList()
    }

    val index = extension.project.service<MetroResolutionService>().cachedIndex(extension)
    return index.graphsForScopes(scopes).mapNotNull { graph -> contributedParent(graph, factoryId) }
  }

  private fun contributedParent(graph: KaGraphDeclaration, factoryId: ClassId): KtClassOrObject? {
    val isExcluded = factoryId in graph.excludes
    if (isExcluded || graph.classId == extensionId) {
      return null
    }

    val element = graph.pointer.element
    if (element == null) {
      return null
    }

    if (!isInjectionSourceFile(element.containingKtFile)) {
      return null
    }

    return element
  }

  private fun parentEdit(
    graph: KtClassOrObject,
    removals: Set<KtElement>,
    dependencies: DependenciesShape,
  ): ParentGraphEdit {
    val alreadyImplements =
      analyze(graph) {
        graph.superTypeListEntries.any { entry ->
          val type = entry.typeReference?.type as? KaClassType
          entry !in removals && type?.classId == dependenciesId
        }
      }

    val overrides = mutableSetOf<KtCallableDeclaration>()
    for (declaration in graph.declarations) {
      if (declaration !is KtCallableDeclaration) {
        continue
      }

      val isOverride = declaration.hasModifier(KtTokens.OVERRIDE_KEYWORD)
      if (isOverride || declaration in removals) {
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

/**
 * Edits gathered from original PSI. [apply] takes every writable copy before it edits anything, so
 * each copy still matches its original.
 */
internal class GraphExtensionConversionPlan(
  private val extension: KtClass,
  private val extensionAnnotation: KtAnnotationEntry,
  private val extensionFqName: String,
  private val dependenciesFqName: String,
  private val factory: ExistingFactory?,
  /** The name for a new nested factory. It's null when the extension doesn't get one. */
  private val newFactoryName: String?,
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
    } else if (newFactoryName != null) {
      addFactory(writableExtension, newFactoryName, psiFactory)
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

    val creator = factory.creator
    val parameters = creator?.valueParameterList
    if (parameters == null) {
      return
    }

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

  private fun addFactory(extension: KtClass, name: String, psiFactory: KtPsiFactory) {
    val declaration =
      psiFactory.createClass(
        """
        @$DEPENDENCY_GRAPH_FACTORY
        fun interface $name {
          fun create(@$INCLUDES $PARAMETER_NAME: $dependenciesFqName): $extensionFqName
        }
        """
          .trimIndent(),
      )

    val added = extension.addDeclaration(declaration)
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
    contributedScopes = contributedScopes,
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
