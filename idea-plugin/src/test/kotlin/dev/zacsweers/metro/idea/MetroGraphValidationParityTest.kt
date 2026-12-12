// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import com.intellij.openapi.components.service
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import dev.zacsweers.metro.compiler.graph.explanation.BindingReason
import dev.zacsweers.metro.idea.graph.MetroGraphValidationService
import dev.zacsweers.metro.idea.index.MetroResolutionService
import org.jetbrains.kotlin.psi.KtFile

/**
 * Compares live Analysis API graph validation with checked-in compiler graph reports. Regenerate
 * the reports with `./gradlew :compiler-tests:test -PupdateTestData=true` when a compiler behavior
 * intentionally changes.
 */
class MetroGraphValidationParityTest : BasePlatformTestCase() {
  private val compilerContracts = CompilerContractReader()

  override fun setUp() {
    super.setUp()
    project.setMetroOptions()
    module.addMetroRuntimeLibrary()
    module.addKotlinStdlibLibrary()
    project.service<MetroGraphValidationService>().clearResults()
  }

  fun testCoreResolutionMatchesCompiler() {
    assertParity(
      ParityCase(
        fixtureName = "CoreGraph",
        graphPath = listOf("parity.core.AppGraph"),
        metadataReport = "CoreGraph/graph-metadata/graph-parity-core-AppGraph.json.txt",
        populatedReport = "CoreGraph/keys-populated/parity/core/AppGraph/Impl.txt",
        validatedReport = "CoreGraph/keys-validated/parity/core/AppGraph/Impl.txt",
        deferredReport = "CoreGraph/keys-deferred/parity/core/AppGraph/Impl.txt",
      ),
    )
  }

  fun testGraphCompositionMatchesCompiler() {
    assertParity(
      ParityCase(
        fixtureName = "CompositionGraph",
        graphPath = listOf("parity.composition.AppGraph"),
        metadataReport =
          "CompositionGraph/graph-metadata/graph-parity-composition-AppGraph.json.txt",
        populatedReport = "CompositionGraph/keys-populated/parity/composition/AppGraph/Impl.txt",
        validatedReport = "CompositionGraph/keys-validated/parity/composition/AppGraph/Impl.txt",
        deferredReport = "CompositionGraph/keys-deferred/parity/composition/AppGraph/Impl.txt",
      ),
    )
  }

  fun testAggregationMatchesCompiler() {
    assertParity(
      ParityCase(
        fixtureName = "AggregationGraph",
        graphPath = listOf("parity.aggregation.AppGraph"),
        metadataReport =
          "AggregationGraph/graph-metadata/graph-parity-aggregation-AppGraph.json.txt",
        populatedReport = "AggregationGraph/keys-populated/parity/aggregation/AppGraph/Impl.txt",
        validatedReport = "AggregationGraph/keys-validated/parity/aggregation/AppGraph/Impl.txt",
        deferredReport = "AggregationGraph/keys-deferred/parity/aggregation/AppGraph/Impl.txt",
        explanationKeys = setOf("parity.aggregation.Repo"),
        explanationRejections = setOf(BindingReason.EXCLUDED, BindingReason.REPLACED),
      ),
    )
  }

  fun testGraphExtensionMatchesCompiler() {
    val fixture = "ExtensionGraph"
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("parity.extension.AppGraph"),
        metadataReport = "$fixture/graph-metadata/graph-parity-extension-AppGraph.json.txt",
        populatedReport = "$fixture/keys-populated/parity/extension/AppGraph/Impl.txt",
        validatedReport = "$fixture/keys-validated/parity/extension/AppGraph/Impl.txt",
        deferredReport = "$fixture/keys-deferred/parity/extension/AppGraph/Impl.txt",
      ),
    )
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("parity.extension.ChildGraph", "parity.extension.AppGraph"),
        populatedReport =
          "$fixture/keys-populated/parity/extension/AppGraph/Impl/ChildGraphImpl.txt",
        validatedReport =
          "$fixture/keys-validated/parity/extension/AppGraph/Impl/ChildGraphImpl.txt",
        deferredReport = "$fixture/keys-deferred/parity/extension/AppGraph/Impl/ChildGraphImpl.txt",
        explanationReport =
          "$fixture/graph-metadata/graph-parity-extension-AppGraph-Impl-ChildGraphImpl.json.txt",
        explanationKeys = setOf("parity.extension.ChildValue", "parity.extension.ParentApi"),
      ),
    )
  }

  fun testScopedParentExtensionMatchesCompiler() {
    val fixture = "ScopedParentExtension"
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("parity.extension.scoped.AppGraph"),
        metadataReport = "$fixture/graph-metadata/graph-parity-extension-scoped-AppGraph.json.txt",
        populatedReport = "$fixture/keys-populated/parity/extension/scoped/AppGraph/Impl.txt",
        validatedReport = "$fixture/keys-validated/parity/extension/scoped/AppGraph/Impl.txt",
        deferredReport = "$fixture/keys-deferred/parity/extension/scoped/AppGraph/Impl.txt",
      ),
    )
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath =
          listOf("parity.extension.scoped.ChildGraph", "parity.extension.scoped.AppGraph"),
        populatedReport =
          "$fixture/keys-populated/parity/extension/scoped/AppGraph/Impl/ChildGraphImpl.txt",
        validatedReport =
          "$fixture/keys-validated/parity/extension/scoped/AppGraph/Impl/ChildGraphImpl.txt",
        deferredReport =
          "$fixture/keys-deferred/parity/extension/scoped/AppGraph/Impl/ChildGraphImpl.txt",
      ),
    )
  }

  fun testMultiParentGraphExtensionMatchesCompiler() {
    val fixture = "MultiParentExtension"
    for (parent in listOf("LeftGraph", "RightGraph")) {
      val reportPath = "parity/extension/multi/$parent/Impl"
      assertParity(
        ParityCase(
          fixtureName = fixture,
          graphPath = listOf("parity.extension.multi.$parent"),
          populatedReport = "$fixture/keys-populated/$reportPath.txt",
          validatedReport = "$fixture/keys-validated/$reportPath.txt",
          deferredReport = "$fixture/keys-deferred/$reportPath.txt",
        ),
      )
      assertParity(
        ParityCase(
          fixtureName = fixture,
          graphPath = listOf("parity.extension.multi.ChildGraph", "parity.extension.multi.$parent"),
          populatedReport = "$fixture/keys-populated/$reportPath/ChildGraphImpl.txt",
          validatedReport = "$fixture/keys-validated/$reportPath/ChildGraphImpl.txt",
          deferredReport = "$fixture/keys-deferred/$reportPath/ChildGraphImpl.txt",
        ),
      )
    }
  }

  fun testUnsignedQualifierArgumentsMatchCompiler() {
    val fixture = "UnsignedQualifierGraph"
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("parity.unsigned.AppGraph"),
        metadataReport = "$fixture/graph-metadata/graph-parity-unsigned-AppGraph.json.txt",
        populatedReport = "$fixture/keys-populated/parity/unsigned/AppGraph/Impl.txt",
        validatedReport = "$fixture/keys-validated/parity/unsigned/AppGraph/Impl.txt",
        deferredReport = "$fixture/keys-deferred/parity/unsigned/AppGraph/Impl.txt",
      ),
    )
  }

  fun testExplicitBindingPrecedenceMatchesCompiler() {
    val fixture = "ExplicitOverInject"
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("parity.precedence.explicitinject.AppGraph"),
        metadataReport =
          "$fixture/graph-metadata/graph-parity-precedence-explicitinject-AppGraph.json.txt",
        populatedReport =
          "$fixture/keys-populated/parity/precedence/explicitinject/AppGraph/Impl.txt",
        validatedReport =
          "$fixture/keys-validated/parity/precedence/explicitinject/AppGraph/Impl.txt",
        deferredReport =
          "$fixture/keys-deferred/parity/precedence/explicitinject/AppGraph/Impl.txt",
        explanationKeys = setOf("parity.precedence.explicitinject.Thing"),
      ),
    )
  }

  fun testQualifiedInjectClassMatchesCompiler() {
    val fixture = "QualifiedInjectClass"
    val reportPath = "parity/qualifiedclass/AppGraph/Impl"
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("parity.qualifiedclass.AppGraph"),
        metadataReport = "$fixture/graph-metadata/graph-parity-qualifiedclass-AppGraph.json.txt",
        populatedReport = "$fixture/keys-populated/$reportPath.txt",
        validatedReport = "$fixture/keys-validated/$reportPath.txt",
        deferredReport = "$fixture/keys-deferred/$reportPath.txt",
        explanationKeys =
          setOf(
            "parity.qualifiedclass.Engine",
            "@parity.qualifiedclass.Chosen parity.qualifiedclass.Engine",
            "parity.qualifiedclass.Wheel",
          ),
      ),
    )
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("parity.qualifiedclass.ChildGraph", "parity.qualifiedclass.AppGraph"),
        populatedReport = "$fixture/keys-populated/$reportPath/ChildGraphImpl.txt",
        validatedReport = "$fixture/keys-validated/$reportPath/ChildGraphImpl.txt",
        deferredReport = "$fixture/keys-deferred/$reportPath/ChildGraphImpl.txt",
      ),
    )
  }

  fun testValidationFailuresMatchCompiler() {
    val cases =
      listOf(
        failureCase("MissingBinding", "missing", hasPopulatedReport = true),
        failureCase("DuplicateBinding", "duplicate", hasPopulatedReport = true),
        failureCase("DependencyCycle", "cycle", hasPopulatedReport = true),
        failureCase("DuplicateMapKey", "mapkey", hasPopulatedReport = true),
        failureCase("EmptyMultibinding", "empty", hasPopulatedReport = true),
        failureCase(
          "EmptyMultibindingWithOtherError",
          "emptysuppressed",
          hasPopulatedReport = true,
        ),
        failureCase("IncompatibleScope", "scope", hasPopulatedReport = true),
        failureCase("ScopeShortNameCollision", "scopecollision", hasPopulatedReport = true),
      )
    for (case in cases) assertParity(case)
  }

  fun testBinaryResolutionMatchesCompiler() {
    assertParity(
      ParityCase(
        fixtureName = "BinaryGraph",
        graphPath = listOf("parity.binary.BinaryGraph"),
        metadataReport = "BinaryGraph/graph-metadata/graph-parity-binary-BinaryGraph.json.txt",
        populatedReport = "BinaryGraph/keys-populated/parity/binary/BinaryGraph/Impl.txt",
        validatedReport = "BinaryGraph/keys-validated/parity/binary/BinaryGraph/Impl.txt",
        deferredReport = "BinaryGraph/keys-deferred/parity/binary/BinaryGraph/Impl.txt",
        sourceModule = "main",
        sourceFile = "BinaryGraph.kt",
        withLibrary = true,
      ),
    )
  }

  fun testSuspendValidationMatchesCompiler() {
    val options = mapOf("enable-suspend-providers" to "true")
    assertParity(
      ParityCase(
        fixtureName = "SuspendGraph",
        graphPath = listOf("parity.suspend.AppGraph"),
        metadataReport = "SuspendGraph/graph-metadata/graph-parity-suspend-AppGraph.json.txt",
        populatedReport = "SuspendGraph/keys-populated/parity/suspend/AppGraph/Impl.txt",
        validatedReport = "SuspendGraph/keys-validated/parity/suspend/AppGraph/Impl.txt",
        deferredReport = "SuspendGraph/keys-deferred/parity/suspend/AppGraph/Impl.txt",
        metroOptions = options,
      ),
    )
    assertParity(
      ParityCase(
        fixtureName = "SuspendFailure",
        graphPath = listOf("parity.suspend.failure.AppGraph"),
        populatedReport = "SuspendFailure/keys-populated/parity/suspend/failure/AppGraph/Impl.txt",
        diagnosticReport = "SuspendFailure.ir.diag.txt",
        metroOptions = options,
      ),
    )
    assertParity(
      ParityCase(
        fixtureName = "SuspendCycle",
        graphPath = listOf("parity.suspend.cycle.AppGraph"),
        populatedReport = "SuspendCycle/keys-populated/parity/suspend/cycle/AppGraph/Impl.txt",
        diagnosticReport = "SuspendCycle.ir.diag.txt",
        metroOptions = options,
      ),
    )
  }

  fun testDerivedBindingsMatchCompiler() {
    val options = mapOf("enable-derived-bindings" to "true")
    val fixture = "DerivedBindingGraph"
    val reportPath = "parity/derived/AppGraph/Impl"
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("parity.derived.AppGraph"),
        metadataReport = "$fixture/graph-metadata/graph-parity-derived-AppGraph.json.txt",
        populatedReport = "$fixture/keys-populated/$reportPath.txt",
        validatedReport = "$fixture/keys-validated/$reportPath.txt",
        deferredReport = "$fixture/keys-deferred/$reportPath.txt",
        metroOptions = options,
      ),
    )
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("parity.derived.ChildGraph", "parity.derived.AppGraph"),
        populatedReport = "$fixture/keys-populated/$reportPath/ChildGraphImpl.txt",
        validatedReport = "$fixture/keys-validated/$reportPath/ChildGraphImpl.txt",
        deferredReport = "$fixture/keys-deferred/$reportPath/ChildGraphImpl.txt",
        metroOptions = options,
      ),
    )
    assertParity(
      ParityCase(
        fixtureName = "AmbiguousDerivedBinding",
        graphPath = listOf("parity.failures.derived.AppGraph"),
        populatedReport =
          "AmbiguousDerivedBinding/keys-populated/parity/failures/derived/AppGraph/Impl.txt",
        diagnosticReport = "AmbiguousDerivedBinding.ir.diag.txt",
        metroOptions = options,
      ),
    )
  }

  fun testParentBindingOverridesMatchCompiler() {
    val options = mapOf(PARENT_BINDING_OVERRIDE_OPTION to "ERROR")

    // Every kind of child declaration, against every kind of inherited declaration.
    val fixture = "ParentBindingOverride"
    val graphPackage = "parity.failures.parentoverride"
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("$graphPackage.ChildGraph", "$graphPackage.AppGraph"),
        populatedReport =
          "$fixture/keys-populated/parity/failures/parentoverride/AppGraph/Impl/ChildGraphImpl.txt",
        diagnosticReport = "$fixture.ir.diag.txt",
        metroOptions = options,
      ),
    )
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("$graphPackage.AppGraph"),
        metroOptions = options,
      ),
    )

    // Only the grandchild reports. Each override names the nearest ancestor that declares the key.
    val chainFixture = "ParentBindingOverrideChain"
    val chainPackage = "parity.failures.parentoverridechain"
    val chain =
      listOf("$chainPackage.GrandchildGraph", "$chainPackage.ChildGraph", "$chainPackage.AppGraph")
    assertParity(
      ParityCase(
        fixtureName = chainFixture,
        graphPath = chain,
        diagnosticReport = "$chainFixture.ir.diag.txt",
        metroOptions = options,
      ),
    )
    for (depth in 1..2) {
      assertParity(
        ParityCase(
          fixtureName = chainFixture,
          graphPath = chain.drop(depth),
          metroOptions = options,
        ),
      )
    }
  }

  /** The compiler reports nothing for these graphs, so the IDE must not either. */
  fun testParentBindingOverrideExclusionsMatchCompiler() {
    val options = mapOf(PARENT_BINDING_OVERRIDE_OPTION to "ERROR")
    val graphPackage = "parity.extension.overrideexclusions"
    val parentNames =
      listOf(
        "SharedContainer",
        "SharedSupertype",
        "PrivateParent",
        "InjectParent",
        "OwnScope",
        "PrivateInput",
      )
    for (name in parentNames) {
      val parent = "$graphPackage.${name}Graph"
      val child = "$graphPackage.${name}ChildGraph"
      for (graphPath in listOf(listOf(child, parent), listOf(parent))) {
        assertParity(
          ParityCase(
            fixtureName = "ParentBindingOverrideExclusions",
            graphPath = graphPath,
            metroOptions = options,
          ),
        )
      }
    }
  }

  /** A scoped `@Inject` class is inherited from the ancestor that owns its scope. */
  fun testScopedInjectClassOverridesMatchCompiler() {
    val options = mapOf(PARENT_BINDING_OVERRIDE_OPTION to "ERROR")
    val fixture = "ParentBindingOverrideScopedInject"
    val graphPackage = "parity.failures.parentoverridescopedinject"
    val chain =
      listOf("$graphPackage.GrandchildGraph", "$graphPackage.ChildGraph", "$graphPackage.AppGraph")
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = chain,
        diagnosticReport = "$fixture.ir.diag.txt",
        metroOptions = options,
      ),
    )
    for (depth in 1..2) {
      assertParity(
        ParityCase(
          fixtureName = fixture,
          graphPath = chain.drop(depth),
          metroOptions = options,
        ),
      )
    }
  }

  /**
   * A qualified scoped `@Inject` class is inherited under both of its keys. A request for both keys
   * with no declaration isn't an override.
   */
  fun testQualifiedScopedInjectClassOverridesMatchCompiler() {
    val options = mapOf(PARENT_BINDING_OVERRIDE_OPTION to "ERROR")
    val fixture = "ParentBindingOverrideQualifiedScopedInject"
    val graphPackage = "parity.failures.parentoverridequalifiedscopedinject"
    val chain = listOf("$graphPackage.ChildGraph", "$graphPackage.AppGraph")
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = chain,
        diagnosticReport = "$fixture.ir.diag.txt",
        metroOptions = options,
      ),
    )
    assertParity(
      ParityCase(fixtureName = fixture, graphPath = chain.drop(1), metroOptions = options),
    )
  }

  /** A map entry with an inherited key is a duplicate map key, next to a regular override. */
  fun testParentMapEntryConflictMatchesCompiler() {
    val options = mapOf(PARENT_BINDING_OVERRIDE_OPTION to "ERROR")
    val fixture = "ParentMapEntryConflict"
    val graphPackage = "parity.failures.parentmapentry"
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("$graphPackage.ChildGraph", "$graphPackage.AppGraph"),
        diagnosticReport = "$fixture.ir.diag.txt",
        metroOptions = options,
      ),
    )
    assertParity(
      ParityCase(
        fixtureName = fixture,
        graphPath = listOf("$graphPackage.AppGraph"),
        metroOptions = options,
      ),
    )
  }

  private fun failureCase(
    fixtureName: String,
    packageName: String,
    hasPopulatedReport: Boolean,
  ): ParityCase {
    val report =
      if (hasPopulatedReport) {
        "$fixtureName/keys-populated/parity/failures/$packageName/AppGraph/Impl.txt"
      } else {
        null
      }
    return ParityCase(
      fixtureName = fixtureName,
      graphPath = listOf("parity.failures.$packageName.AppGraph"),
      populatedReport = report,
      diagnosticReport = "$fixtureName.ir.diag.txt",
    )
  }

  private fun assertParity(case: ParityCase) {
    project.setMetroOptions(*case.metroOptions.map { it.key to it.value }.toTypedArray())
    val runComparison = {
      val source = compilerContracts.source(case)
      val file =
        myFixture.configureByText(case.sourceFile ?: "${case.fixtureName}.kt", source) as KtFile
      val index = project.service<MetroResolutionService>().awaitIndex(file)
      val graphName = case.graphPath.first()
      val graph = index.graphs.single { it.classId?.asFqNameString() == graphName }
      val context =
        index.contextsFor(graph).single { context ->
          context.chain.mapNotNull { it.classId?.asFqNameString() } == case.graphPath
        }
      val result =
        project.service<MetroGraphValidationService>().validate(file, context).requireCompleted()
      val expected = compilerContracts.contract(case)
      val actual = ValidationContract.fromIdea(context, index, result)
      expected.assertMatches(actual, case.fixtureName)
      if (case.explanationKeys.isNotEmpty() || case.explanationRejections.isNotEmpty()) {
        assertEquals(
          "${case.fixtureName} binding explanations for ${case.graphPath}",
          compilerContracts.explanations(case),
          ideaExplanationContract(case, context, index),
        )
      }
    }
    if (case.withLibrary) {
      module.withMetroLibFixtureLibrary { runComparison() }
    } else {
      runComparison()
    }
  }

  private companion object {
    const val PARENT_BINDING_OVERRIDE_OPTION = "parent-binding-override-severity"
  }
}
