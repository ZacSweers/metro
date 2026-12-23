// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import com.google.common.truth.Truth.assertThat
import com.tschuchort.compiletesting.SourceFile
import dev.zacsweers.metro.compiler.MetroCompilerTest
import dev.zacsweers.metro.compiler.api.ContributionHint
import dev.zacsweers.metro.compiler.api.GraphContribution
import dev.zacsweers.metro.compiler.circuit.CircuitDiagnostics
import dev.zacsweers.metro.compiler.circuit.CircuitFirExtension
import dev.zacsweers.metro.compiler.circuit.CircuitSymbols
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.compat.CompatTypeResolver
import dev.zacsweers.metro.compiler.fir.generators.InjectedClassFirGenerator.InjectedClass
import dev.zacsweers.metro.compiler.hilt.HiltSessionComponent
import dev.zacsweers.metro.compiler.hilt.hilt
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.assertFails
import kotlin.test.assertSame
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.SessionConfiguration
import org.jetbrains.kotlin.fir.extensions.FirDeclarationPredicateRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionSessionComponent
import org.jetbrains.kotlin.fir.resolve.providers.FirProvider
import org.jetbrains.kotlin.fir.resolve.providers.FirSymbolProvider
import org.jetbrains.kotlin.fir.resolve.providers.firProvider
import org.jetbrains.kotlin.fir.resolve.providers.impl.FirProviderImpl
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.scopes.kotlinScopeProvider
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol
import org.jetbrains.kotlin.fir.types.FirResolvedTypeRef
import org.jetbrains.kotlin.fir.types.FirUserTypeRef
import org.jetbrains.kotlin.name.ClassId
import org.junit.Test

@OptIn(SessionConfiguration::class)
class ContributionLookupTest : MetroCompilerTest() {
  @Test
  fun circuitRetriesFactoryHintsWhenTheSourceFileBecomesAvailable() {
    val session =
      compileForLookup(
        source(
          """
          import kotlin.reflect.KClass

          annotation class CircuitInject(val screen: KClass<*>, val scope: KClass<*>)
          """
            .trimIndent(),
          packageName = "com.slack.circuit.codegen.annotations",
        ),
        source(
          """
          import com.slack.circuit.codegen.annotations.CircuitInject

          object HomeScreen
          abstract class HomeScope

          @CircuitInject(HomeScreen::class, HomeScope::class)
          fun Home() = Unit
          """
            .trimIndent(),
        ),
      )
    val generator = CircuitFirExtension(session, session.compatContext)

    // The annotation index knows about Home before FIR can find its source file.
    val files = session.firProvider
    session.register(FirProvider::class, FirProviderImpl(session, session.kotlinScopeProvider))
    assertThat(generator.getContributionHints()).isEmpty()

    session.register(FirProvider::class, files)
    assertThat(generator.getContributionHints())
      .containsExactly(
        ContributionHint(
          ClassId.fromString("test/HomeFactory"),
          ClassId.fromString("test/HomeScope"),
        ),
      )
  }

  @Test
  fun hiltRetriesEntryPointsWhenTheComponentScopeBecomesAvailable() {
    val session =
      compileForLookup(
        source(
          """
          import kotlin.reflect.KClass

          annotation class InstallIn(vararg val value: KClass<*>)
          annotation class EntryPoint
          annotation class DefineComponent
          """
            .trimIndent(),
          packageName = "dagger.hilt",
        ),
        source(
          """
          import dagger.hilt.*

          @javax.inject.Scope
          annotation class UserScope

          @UserScope
          @DefineComponent
          interface UserComponent

          @EntryPoint
          @InstallIn(UserComponent::class)
          interface UserEntryPoint
          """
            .trimIndent(),
        ),
      )
    val hilt = session.hilt
    val scope = ClassId.fromString("test/UserScope")

    // Hilt can read @InstallIn before the symbol provider can resolve UserComponent.
    val symbols = session.symbolProvider
    val empty = FirProviderImpl(session, session.kotlinScopeProvider)
    session.register(FirSymbolProvider::class, empty.symbolProvider)
    assertThat(hilt.getContributions(scope)).isEmpty()

    session.register(FirSymbolProvider::class, symbols)
    assertThat(hilt.getContributions(scope))
      .containsExactly(GraphContribution.Supertype(ClassId.fromString("test/UserEntryPoint")))
  }

  @Test
  fun canceledParentLookupRetriesInTheSameSession() {
    val retry = factoryLookup()

    // Kotlin compile testing only exposes the unshaded IntelliJ API at runtime.
    val processCanceled =
      Class.forName("com.intellij.openapi.progress.ProcessCanceledException")
        .getConstructor()
        .newInstance() as Exception

    for (cancellation in listOf(processCanceled, CancellationException("Canceled"))) {
      assertSame(cancellation, assertFails { retry { throw cancellation } })
    }

    val fresh = factoryLookup()
    val expected = fresh(null)
    assertThat(expected).isEqualTo(ClassKind.CLASS)
    assertThat(retry(null)).isEqualTo(expected)
  }

  @Test
  fun incompleteParentDuringIndexingDoesNotPreventFactoryGeneration() {
    val lookup = factoryLookup()
    assertThat(lookup { error("Incomplete supertype") }).isEqualTo(ClassKind.OBJECT)
    assertThat(lookup(null)).isEqualTo(ClassKind.CLASS)
  }

  /** Restore the written supertype so the IDE lookup runs before FIR resolves the parent. */
  @OptIn(SymbolInternals::class)
  private fun factoryLookup(): (CompatTypeResolver?) -> ClassKind {
    val session =
      compileForLookup(
        source(
          """
          @HasMemberInjections
          abstract class Parent {
            @Inject lateinit var value: String
          }

          @Inject class Child : Parent()
          """
            .trimIndent(),
        ),
      )
    val child =
      session.symbolProvider.getClassLikeSymbolByClassId(ClassId.fromString("test/Child"))
        as FirRegularClassSymbol
    val injected =
      InjectedClass(
        session,
        child,
        isConstructorInjected = true,
        constructorParameters = emptyList(),
        isAssistedInject = false,
      )

    val parent = child.fir.superTypeRefs.single() as FirResolvedTypeRef
    child.fir.replaceSuperTypeRefs(listOf(parent.delegatedTypeRef as FirUserTypeRef))

    val resolved = CompatTypeResolver { parent }
    return { resolver -> injected.factoryKind(session, resolver ?: resolved, isIde = true) }
  }

  private fun compileForLookup(vararg sources: SourceFile): FirSession {
    val registrar = LookupRegistrar()
    compile(*sources, compilationBlock = { compilerPluginRegistrars += registrar })
    return registrar.session
  }

  /** Let Kotlin index the annotations without running the generators before the first query. */
  private class LookupRegistrar : CompilerPluginRegistrar() {
    override val pluginId = "test.contribution-lookup"
    override val supportsK2 = true
    lateinit var session: FirSession

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
      val registrar =
        object : FirExtensionRegistrar() {
          override fun ExtensionRegistrarContext.configurePlugin() {
            +::HiltSessionComponent
            +{ source: FirSession ->
              session = source
              CircuitPredicates(source)
            }
          }
        }
      with(CompatContext.create()) { registerFirExtensionCompat(registrar) }
    }
  }

  private class CircuitPredicates(session: FirSession) : FirExtensionSessionComponent(session) {
    override fun FirDeclarationPredicateRegistrar.registerPredicates() {
      val compat = session.compatContext
      val symbols = CircuitSymbols.Fir(session, CircuitDiagnostics(compat), compat)
      session.register(CircuitSymbols.Fir::class, symbols)
      register(symbols.injectPredicate)
    }
  }
}
