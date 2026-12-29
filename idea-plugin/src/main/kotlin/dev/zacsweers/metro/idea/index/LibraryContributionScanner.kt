// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea.index

import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.SmartPointerManager
import com.intellij.psi.SmartPsiElementPointer
import com.intellij.psi.search.GlobalSearchScope
import dev.zacsweers.metro.compiler.MetroClassIds
import dev.zacsweers.metro.compiler.MetroHints
import dev.zacsweers.metro.compiler.MetroOptions
import dev.zacsweers.metro.idea.PLUGIN_ID
import dev.zacsweers.metro.idea.annotationScopeKeys
import dev.zacsweers.metro.idea.classLiteralClassId
import dev.zacsweers.metro.idea.hasAnyAnnotation
import dev.zacsweers.metro.idea.index.graph.GraphMemberExtractor
import dev.zacsweers.metro.idea.index.graph.graphExtensionFactoryTarget
import dev.zacsweers.metro.idea.index.graph.graphReference
import dev.zacsweers.metro.idea.index.snapshot.SnapshotReadExecutor
import dev.zacsweers.metro.idea.model.ConsumerEntry
import dev.zacsweers.metro.idea.model.ContributionEntry
import dev.zacsweers.metro.idea.model.GraphDeclarationId
import dev.zacsweers.metro.idea.model.GraphReference
import dev.zacsweers.metro.idea.model.HintAvailability
import dev.zacsweers.metro.idea.model.KaBinding
import dev.zacsweers.metro.idea.model.KaGraphDeclaration
import dev.zacsweers.metro.idea.model.KaTypeKey
import org.jetbrains.kotlin.analysis.api.KaExperimentalApi
import org.jetbrains.kotlin.analysis.api.KaPlatformInterface
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.analyze
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotation
import org.jetbrains.kotlin.analysis.api.annotations.KaAnnotationValue
import org.jetbrains.kotlin.analysis.api.components.createUseSiteVisibilityChecker
import org.jetbrains.kotlin.analysis.api.platform.projectStructure.KaResolutionScope
import org.jetbrains.kotlin.analysis.api.projectStructure.KaModule
import org.jetbrains.kotlin.analysis.api.projectStructure.KaModuleProvider
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedClassSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedFunctionSymbol
import org.jetbrains.kotlin.analysis.api.symbols.KaSymbolVisibility
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.analysis.decompiler.stub.file.ClsKotlinBinaryClassCache
import org.jetbrains.kotlin.idea.stubindex.KotlinTopLevelFunctionFqnNameIndex
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration

/** Reads binary contribution declarations before their graph members seed dependency lookup. */
internal class LibraryContributionScanner(
  private val project: Project,
  private val options: MetroOptions,
  private val graphs: List<KaGraphDeclaration>,
  private val sourceContributions: List<ContributionEntry>,
  private val consumers: List<ConsumerEntry>,
) {
  private val pointerManager = SmartPointerManager.getInstance(project)
  private val processedLibraryContributionScopes = hashSetOf<ContributionHintId>()
  private val scannedScopes = hashSetOf<ClassId>()

  // Discovery owns these sets until it publishes the bindings from all hint batches.
  private val publicContainerScopes = mutableMapOf<GraphDeclarationId, MutableSet<ClassId>>()

  /**
   * Each hint owns its visibility checks and extracted metadata. The caller merges successful reads
   * in index order, preserving the first visible declaration for each class and scope.
   */
  suspend fun scan(
    scopeIds: Set<ClassId>,
    executor: SnapshotReadExecutor,
  ): LibraryContributionScan {
    val scopes = scopeIds.filter { scannedScopes.add(it) }
    if (scopes.isEmpty()) {
      return LibraryContributionScan.EMPTY
    }
    val batch = executor.read { discoverHints(scopes) }
    val captured =
      executor.map(batch.hints, ::describeHint) { hint -> captureHint(hint, batch.useSites) }
    val bindings = mutableListOf<KaBinding>()
    val contributions = mutableListOf<ContributionEntry>()
    val graphInterfaces = mutableListOf<GraphInterfaceSurface>()
    val factoryInputs = mutableListOf<FactoryInputEntry>()
    val references = mutableListOf<LibraryGraphRequest>()
    val dependencies = SourceClassDependencies.Builder(pointerManager, batch.dependencies)
    for (hint in captured) {
      ProgressManager.checkCanceled()
      dependencies.include(hint.dependencies)
      val id = hint.id ?: continue
      if (!processedLibraryContributionScopes.add(id)) {
        continue
      }

      bindings += hint.metadata.bindings
      addContainerMembers(id, hint.containerMembers, bindings)
      contributions += hint.metadata.contributions
      graphInterfaces += hint.metadata.graphInterfaces
      factoryInputs += hint.factoryInputs
      references += hint.references
    }
    return LibraryContributionScan(
      LibraryContributions(bindings, contributions, graphInterfaces),
      factoryInputs,
      references,
      dependencies.build(),
    )
  }

  /** Public hints share one set of container members. Each hint keeps its own replacements. */
  private fun addContainerMembers(
    id: ContributionHintId,
    members: List<GraphInterfaceBinding>,
    bindings: MutableList<KaBinding>,
  ) {
    if (members.isEmpty()) {
      return
    }

    val scopes = publicContainerScopes.getOrPut(id.declaration, ::linkedSetOf)
    scopes += id.scopeId
    if (scopes.size > 1) {
      return
    }

    for (member in members) {
      ProgressManager.checkCanceled()
      bindings +=
        member.data.toKaBinding(
          member.pointer,
          originClassId = id.declaration.classId,
          contributionScopes = scopes,
        )
    }
  }

  /**
   * Discovers contributions from compiled dependencies the way the compiler does for classpath
   * merging (`ContributionHintFirGenerator` / `ContributedInterfaceSupertypeGenerator`): scanning
   * top-level hint functions in the `metro.hints` package, named after the scope class, whose
   * single parameter type is the contributing class. Only pointers leave this discovery read.
   */
  private fun discoverHints(scopeIds: List<ClassId>): HintBatch {
    val fileIndex = ProjectFileIndex.getInstance(project)
    val allScope = GlobalSearchScope.allScope(project)
    val hints = mutableListOf<LibraryHint>()
    for (scopeId in scopeIds) {
      ProgressManager.checkCanceled()
      val hintFqName = MetroHints.hintCallableId(scopeId).asSingleFqName().asString()
      for (hintFunction in KotlinTopLevelFunctionFqnNameIndex[hintFqName, project, allScope]) {
        ProgressManager.checkCanceled()
        val virtualFile = hintFunction.containingFile.virtualFile ?: continue
        // Project-source contributions are already covered by the annotation sweeps; hints only
        // exist as generated declarations in binaries.
        if (fileIndex.isInContent(virtualFile)) {
          continue
        }
        hints +=
          LibraryHint(
            scopeId,
            pointerManager.createSmartPsiElementPointer(hintFunction),
            hintFunction.hasModifier(KtTokens.INTERNAL_KEYWORD) ||
              hintFunction.hasModifier(KtTokens.PRIVATE_KEYWORD),
          )
      }
    }
    val dependencies = SourceClassDependencies.Builder(pointerManager)
    val useSites =
      sourceUseSitesByModule(project, graphs, sourceContributions, consumers).map { [module, site]
        ->
        val file = site.containingFile
        dependencies.recordContext(file)
        HintUseSite(module, ptr(site))
      }
    // Retain these stamps even when no hints exist or a context disappears before its worker runs.
    return HintBatch(hints, useSites, dependencies.build())
  }

  private fun describeHint(hint: LibraryHint): IndexBuildFile {
    val function = hint.pointer.element
    val file = function?.containingFile?.virtualFile
    return IndexBuildFile(
      hint.scopeId.asSingleFqName().asString(),
      file?.presentableUrl ?: "Contribution hint",
    )
  }

  /** Resolves one hint's complete visibility and declaration within a single retryable read. */
  private fun captureHint(hint: LibraryHint, useSites: List<HintUseSite>): CapturedHint {
    val dependencies = SourceClassDependencies.Builder(pointerManager)
    // Visibility can reject a hint or fail to resolve its type. Those reads still depend on the
    // source contexts from which the binary declaration was examined.
    for (site in useSites) {
      val file = site.context.element?.containingFile ?: continue
      dependencies.recordContext(file)
    }
    fun empty(): CapturedHint =
      CapturedHint(
        null,
        LibraryContributions(emptyList(), emptyList(), emptyList()),
        emptyList(),
        emptyList(),
        dependencies.build(),
      )
    val function = hint.pointer.element ?: return empty()
    val containerId = function.providerContainerId()

    // A public container can expose providers from an internal implementation.
    val requiresVisibilityCheck = hint.isNonPublic && containerId == null
    val visibleSites = visibleUseSites(function, useSites, requiresVisibilityCheck)
    val context = visibleSites.firstOrNull()?.context?.element ?: return empty()
    val availability =
      if (requiresVisibilityCheck) {
        HintAvailability(visibleSites.mapTo(linkedSetOf()) { it.module })
      } else {
        null
      }
    return processLibraryHint(
      function,
      hint.scopeId,
      containerId,
      context,
      availability,
      dependencies,
    ) ?: empty()
  }

  private fun processLibraryHint(
    hintFunction: KtNamedFunction,
    scopeId: ClassId,
    containerId: ClassId?,
    context: KtElement,
    hintAvailability: HintAvailability?,
    dependencies: SourceClassDependencies.Builder,
  ): CapturedHint? =
    analyze(context) {
      val bindings = mutableListOf<KaBinding>()
      val contributions = mutableListOf<ContributionEntry>()
      val graphInterfaces = mutableListOf<GraphInterfaceSurface>()
      val factoryInputs = mutableListOf<FactoryInputEntry>()
      val references = mutableListOf<LibraryGraphRequest>()
      val fileIndex = ProjectFileIndex.getInstance(project)
      val recordFile: (PsiFile) -> Unit = { file ->
        val virtualFile = file.virtualFile
        if (virtualFile != null && fileIndex.isInContent(virtualFile)) {
          dependencies.record(file, context.containingFile?.virtualFile)
        }
      }
      val recordReference: (GraphReference) -> Unit = { reference ->
        references += LibraryGraphRequest.capture(project, pointerManager, reference, context)
      }
      val symbol = hintFunction.symbol as? KaNamedFunctionSymbol ?: return@analyze null
      val contributedType =
        symbol.valueParameters.singleOrNull()?.returnType?.fullyExpandedType ?: return@analyze null
      val source =
        (contributedType as? KaClassType)?.symbol as? KaNamedClassSymbol ?: return@analyze null
      val classSymbol =
        if (containerId == null) {
          source
        } else {
          val sourceId = source.classId ?: return@analyze null
          val container = findClass(containerId) as? KaNamedClassSymbol ?: return@analyze null
          if (!container.isProviderContainerFor(sourceId, scopeId)) {
            return@analyze null
          }

          container
        }

      val ktClass = classSymbol.psi as? KtClassOrObject ?: return@analyze null
      recordFile(ktClass.containingFile)
      val id =
        ContributionHintId(
          GraphDeclarationId(classSymbol.classId, ktClass.containingFile.virtualFile),
          scopeId,
        )
      val containerMembers = mutableListOf<GraphInterfaceBinding>()
      fun captured(): CapturedHint =
        CapturedHint(
          id,
          LibraryContributions(bindings, contributions, graphInterfaces),
          factoryInputs,
          references,
          dependencies.build(),
          containerMembers,
        )

      // Contribution-provider containers carry @Origin pointing back at the real contributing
      // class; prefer it for presentation and as the contribution anchor.
      val originClassIds = contributionOriginClassIds(classSymbol, options, recordFile)
      val originClassId = originClassIds.firstOrNull()
      val originPsi = originClassId?.let { findClass(it)?.psi as? KtClassOrObject }
      originPsi?.containingFile?.let(recordFile)
      val contributionAnchor = originPsi ?: ktClass

      val contributedClassId = originClassId ?: ktClass.getClassId()
      val originSymbol =
        if (originPsi != null && originPsi != ktClass) {
          originPsi.symbol as? KaNamedClassSymbol
        } else {
          null
        }

      // Each hint represents one scope on both the container and its origin.
      val classReplaces = classSymbol.replacementsByScope(options)[scopeId].orEmpty()
      val originReplaces = originSymbol?.replacementsByScope(options)?.get(scopeId).orEmpty()
      val replacementsByScope =
        if (classReplaces.isEmpty() && originReplaces.isEmpty()) {
          emptyMap()
        } else {
          mapOf(scopeId to (classReplaces + originReplaces))
        }

      val hintScopes = setOf(scopeId)
      val childType =
        if (classSymbol.hasAnyAnnotation(options.graphExtensionFactoryAnnotations)) {
          graphExtensionFactoryTarget(contributedType, options, recordFile)
        } else {
          null
        }
      val childReference = childType?.graphReference()
      val contributingClass = originSymbol ?: classSymbol
      val contribution =
        ContributionEntry(
          pointerManager.createSmartPsiElementPointer(contributionAnchor),
          hintScopes,
          contributedClassId,
          hintAvailability,
          kind = contributingClass.contributionKind(options),
          replacementsByScope = replacementsByScope,
          graphExtension = childReference,
          originClassIds = originClassIds,
        )
      contributions += contribution
      if (childReference != null) {
        recordReference(childReference)
      }
      if (contribution.kind == ContributionEntry.Kind.GRAPH_INTERFACE) {
        val interfaceType = contributedType
        // Implicit extension creators bind their parameters in the child they create. A factory
        // input's leading instance joins the bindings the same way binary graph reads add it.
        val onFactoryInput: (FactoryInputEntry) -> Unit = { input ->
          val instance = input.bindings.firstOrNull()
          if (instance is KaBinding.BoundInstance) {
            bindings += instance
          }
          factoryInputs += input
        }
        val graphMembers =
          GraphMemberExtractor(
            options,
            pointerManager,
            bindings,
            recordFile,
            { _, _ -> },
            {},
            onFactoryInput = onFactoryInput,
          )
        val surface = graphMembers.interfaceSurface(this, contribution, interfaceType)
        graphInterfaces += surface
        for (reference in surface.extensionCreations) {
          recordReference(reference)
        }
        return@analyze captured()
      }

      // Compiled annotations can lose the type arguments of binding<T>().
      // Generated member signatures preserve those types. Provider containers hold @Provides
      // members directly. Contributed classes hold nested interfaces with @Binds members per scope.
      val memberHolders = mutableListOf(ktClass)
      var hasGeneratedAliases = false
      if (classSymbol.annotations.none { it.classId == MetroClassIds.metroContribution }) {
        for (holder in ktClass.declarations.filterIsInstance<KtClassOrObject>()) {
          val marker =
            holder.symbol.annotations.firstOrNull { it.classId == MetroClassIds.metroContribution }
          if (marker != null) {
            if (scopeId !in annotationScopeKeys(marker)) {
              continue
            }

            hasGeneratedAliases = true
          }

          memberHolders += holder
        }
      }

      // Inferring aliases again from the class can override the compiled priority.
      for (data in ktClass.bindingData(this, options, recordFile)) {
        if (data.isClassContribution && hasGeneratedAliases) {
          continue
        }

        if (data.contributionScopes.isNotEmpty() && scopeId !in data.contributionScopes) {
          continue
        }

        bindings +=
          data.toKaBinding(
            ptr(ktClass),
            originClassId = data.originClassId ?: contributedClassId,
            replaces = data.replaces + classReplaces,
            contributionScopes = hintScopes,
            hintAvailability = hintAvailability,
          )
      }

      // Restricted hints and generated providers have their own visibility or scope rules.
      val isPublicContainer = hintAvailability == null && originClassId == null
      val shareMembers =
        isPublicContainer && contribution.kind == ContributionEntry.Kind.BINDING_CONTAINER

      for (holder in memberHolders) {
        ProgressManager.checkCanceled()

        // The container also owns its companion's providers.
        val isCompanion = holder is KtObjectDeclaration && holder.isCompanion()
        val belongsToContainer = holder == ktClass || isCompanion

        val staticMembers =
          (holder.symbol as? KaNamedClassSymbol)
            ?.staticDeclaredMemberScope
            ?.callables
            ?.mapNotNull { it.psi as? KtCallableDeclaration }
            .orEmpty()
        val members =
          (holder.declarations.filterIsInstance<KtCallableDeclaration>() + staticMembers).distinct()
        for (member in members) {
          val memberSymbol = member.symbol
          val marker =
            memberSymbol.annotations.singleOrNull { it.classId == MetroClassIds.metroContribution }
          if (marker != null && scopeId !in annotationScopeKeys(marker)) {
            continue
          }

          val isContainerMember = belongsToContainer && marker == null
          for (data in member.bindingData(this, options, recordFile)) {
            if (shareMembers && isContainerMember) {
              containerMembers += GraphInterfaceBinding(ptr(member), data)
              continue
            }

            val key =
              if (marker != null && memberSymbol is KaNamedFunctionSymbol) {
                contributionKey(data.key, memberSymbol, contributingClass)
              } else {
                data.key
              }

            bindings +=
              data.toKaBinding(
                ptr(member),
                key = key,
                originClassId = contributedClassId,
                implementationName =
                  data.implementationName ?: originClassId?.shortClassName?.asString(),
                replaces = classReplaces,
                contributionScopes = hintScopes,
                priority = marker?.intArgument("priority") ?: data.priority,
                isClassContribution = marker != null || data.isClassContribution,
                hintAvailability = hintAvailability,
              )
          }
        }
      }
      captured()
    }

  /**
   * Binary aliases and providers can lose `T & Any`. The contributing class keeps it on the
   * supertype. Use the generated function's type parameters so its dependencies still match.
   */
  private fun KaSession.contributionKey(
    declared: KaTypeKey,
    function: KaNamedFunctionSymbol,
    origin: KaNamedClassSymbol,
  ): KaTypeKey {
    val parameters = function.typeParameters
    if (parameters.isEmpty() || parameters.size != origin.typeParameters.size) {
      return declared
    }

    val target = declared.type.classId ?: return declared
    val supertype =
      origin.superTypes.singleOrNull { (it.fullyExpandedType as? KaClassType)?.classId == target }
        ?: return declared

    val substitutions =
      origin.typeParameters.zip(parameters) { parameter, generated ->
        parameter to typeCreator.typeParameterType(generated)
      }
    val type = createSubstitutor(substitutions.toMap()).substitute(supertype)
    return typeKey(type, declared.qualifier)
  }

  /**
   * Public hints stop at the first module containing the declaration. Internal/private hints retain
   * every visible use site so friend and source-set rules remain authoritative. Classpath filtering
   * keeps unrelated module/hint pairs outside Analysis API sessions.
   */
  @OptIn(KaExperimentalApi::class, KaPlatformInterface::class)
  private fun visibleUseSites(
    function: KtNamedFunction,
    useSites: List<HintUseSite>,
    requiresVisibilityCheck: Boolean,
  ): List<HintUseSite> {
    val result = mutableListOf<HintUseSite>()
    for (site in useSites) {
      ProgressManager.checkCanceled()
      val context = site.context.element ?: continue
      val resolutionScope = KaResolutionScope.forModule(site.module)
      if (!resolutionScope.contains(function)) {
        continue
      }
      if (!requiresVisibilityCheck) {
        return listOf(site)
      }
      val visible =
        analyze(context) {
          val checker =
            createUseSiteVisibilityChecker(
              useSiteFile = context.containingKtFile.symbol,
              receiverExpression = null,
              position = context,
            )
          val symbol = function.symbol as? KaNamedFunctionSymbol
          symbol != null && checker.isVisible(symbol)
        }
      if (visible) {
        result += site
      }
    }
    return result
  }

  private fun ptr(element: KtElement): SmartPsiElementPointer<KtElement> {
    return pointerManager.createSmartPsiElementPointer(element)
  }

  private class LibraryHint(
    val scopeId: ClassId,
    val pointer: SmartPsiElementPointer<KtNamedFunction>,
    val isNonPublic: Boolean,
  )

  private class HintUseSite(val module: KaModule, val context: SmartPsiElementPointer<KtElement>)

  private class HintBatch(
    val hints: List<LibraryHint>,
    val useSites: List<HintUseSite>,
    val dependencies: SourceClassDependencies,
  )

  private data class ContributionHintId(val declaration: GraphDeclarationId, val scopeId: ClassId)

  /** A successful read owns all of its output until ordered acceptance. */
  private class CapturedHint(
    val id: ContributionHintId?,
    val metadata: LibraryContributions,
    /** Inputs of implicit extension creators that this hint's graph interface declares. */
    val factoryInputs: List<FactoryInputEntry>,
    val references: List<LibraryGraphRequest>,
    val dependencies: SourceClassDependencies,
    val containerMembers: List<GraphInterfaceBinding> = emptyList(),
  )
}

/** Detached metadata and graph work discovered by one ordered hint batch. */
internal class LibraryContributionScan(
  val metadata: LibraryContributions,
  /**
   * Inputs of contributed implicit extension creators. They merge with binary graph inputs, because
   * each one belongs to the binary child it creates.
   */
  val factoryInputs: List<FactoryInputEntry>,
  val references: List<LibraryGraphRequest>,
  val dependencies: SourceClassDependencies,
) {
  companion object {
    val EMPTY =
      LibraryContributionScan(
        LibraryContributions(emptyList(), emptyList(), emptyList()),
        emptyList(),
        emptyList(),
        SourceClassDependencies.EMPTY,
      )
  }
}

/** Binary metadata captured without retaining Analysis API symbols or types. */
internal class LibraryContributions(
  val bindings: List<KaBinding>,
  val contributions: List<ContributionEntry>,
  val graphInterfaces: List<GraphInterfaceSurface>,
)

/** Keeps one source context per compilation module for classpath discovery and lookup. */
internal fun sourceUseSitesByModule(
  project: Project,
  graphs: List<KaGraphDeclaration>,
  contributions: List<ContributionEntry>,
  consumers: List<ConsumerEntry>,
): Map<KaModule, KtElement> {
  val result = linkedMapOf<KaModule, KtElement>()
  val fileIndex = ProjectFileIndex.getInstance(project)

  fun addUseSite(element: PsiElement?) {
    if (element !is KtElement) {
      return
    }
    val virtualFile = element.containingFile?.virtualFile ?: return
    if (!fileIndex.isInContent(virtualFile)) {
      return
    }
    val module = KaModuleProvider.getModule(project, element, useSiteModule = null)
    result.putIfAbsent(module, element)
  }

  graphs.forEach { addUseSite(it.pointer.element) }
  contributions.forEach { addUseSite(it.pointer.element) }
  consumers.forEach { addUseSite(it.pointer.element) }
  return result
}

/** FIR hints for IR-generated providers record the container ID on the single hint in the file. */
private fun KtNamedFunction.providerContainerId(): ClassId? {
  val file = containingKtFile.virtualFile ?: return null
  if (file.extension != "class") {
    return null
  }

  val binary = ClsKotlinBinaryClassCache.getInstance().getKotlinBinaryClass(file) ?: return null
  val header = binary.classHeader
  val strings = header.strings ?: return null
  if (PLUGIN_ID !in strings) {
    return null
  }

  val [names, pkg] = JvmProtoBufUtil.readPackageDataFrom(header.data ?: return null, strings)
  val hint = pkg.functionList.singleOrNull() ?: return null
  val plugin =
    hint.compilerPluginDataList.singleOrNull { names.getString(it.pluginId) == PLUGIN_ID }
  return plugin?.let { ClassId.fromString(it.data.toStringUtf8()) }
}

/** Mirrors the compiler's validation before bypassing the source hint's visibility. */
private fun KaNamedClassSymbol.isProviderContainerFor(
  sourceId: ClassId,
  scopeId: ClassId,
): Boolean {
  if (
    visibility != KaSymbolVisibility.PUBLIC ||
      annotations.none { it.classId == MetroClassIds.bindingContainer }
  ) {
    return false
  }

  val contributes = annotations.any {
    it.classId == MetroClassIds.contributesTo && scopeId in annotationScopeKeys(it)
  }
  if (!contributes) {
    return false
  }

  val origin = annotations.singleOrNull { it.classId == MetroClassIds.origin } ?: return false
  val value = origin.arguments.firstOrNull { it.name.asString() == "value" } ?: return false
  return origin.stringArgument("context") == "contribution_provider" &&
    classLiteralClassId(value.expression) == sourceId
}

private fun KaAnnotation.stringArgument(name: String): String? {
  val argument = arguments.firstOrNull { it.name.asString() == name } ?: return null
  return (argument.expression as? KaAnnotationValue.ConstantValue)?.value?.value as? String
}
