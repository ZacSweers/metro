// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.api.fir

import dev.zacsweers.metro.compiler.api.MetroExtensionRegistrar
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataKey
import org.jetbrains.kotlin.fir.declarations.FirDeclarationDataRegistry
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.name.ClassId

/**
 * Extension point for third-party code generators to plug into Metro's FIR declaration generation
 * pipeline.
 *
 * This allows extensions to generate code that can be consumed by Metro's native declaration
 * generators in the same compilation, working around the limitation that FIR declaration generators
 * normally cannot see each other's generated code.
 *
 * Register the generator with [MetroExtensionRegistrar.firDeclarations]. It runs before Metro's
 * native generators in the same session.
 *
 * ## Example
 *
 * ```kotlin
 * class MyExtension(session: FirSession) : MetroFirDeclarationGenerationExtension(session) {
 *
 *   override fun FirDeclarationPredicateRegistrar.registerPredicates() {
 *     register(myCustomPredicate)
 *   }
 *
 *   override fun getNestedClassifiersNames(
 *     classSymbol: FirClassSymbol<*>,
 *     context: NestedClassGenerationContext,
 *   ): Set<Name> {
 *     // Return names of classes to generate
 *   }
 *
 *   // Implement other generation functions as needed...
 *
 * }
 *
 * class MyPlugin : MetroCompilerExtension {
 *   override fun MetroExtensionRegistrar.register() {
 *     firDeclarations(::MyExtension)
 *   }
 * }
 * ```
 *
 * ## Ordering
 *
 * Metro combines external and native results in registration order.
 * - For functions returning sets (like [getNestedClassifiersNames]), results from all extensions
 *   are accumulated
 * - For functions returning single values (like [generateNestedClassLikeDeclaration]), external
 *   extensions get first chance to return a non-null value
 */
public abstract class MetroFirDeclarationGenerationExtension(session: FirSession) :
  FirDeclarationGenerationExtension(session) {

  /** Enable only if this extension generates code in FIR that should be visible in the IDE. */
  public open val enableFirInIde: Boolean
    get() = false

  /**
   * Returns supertype contribution targets that should have Metro's standard nested
   * `MetroContribution` interface generated on them, treating them as if they were declared with
   * `@ContributesTo(scope)`.
   *
   * Use this when an interop annotation, such as Hilt's `@InstallIn @EntryPoint`, should
   * participate in Metro's existing contribution codegen instead of reimplementing nested-class
   * generation in the extension.
   *
   * @return List of contribution targets, empty by default
   */
  public open fun getContributionTargets(): List<ContributionTarget> = emptyList()

  /**
   * Declares that [contributingClassId]'s instances should be merged onto every
   * `@DependencyGraph(<scope>)` whose `<scope>` equals [scope]. Metro generates the same nested
   * `MetroContribution`-annotated interface it generates for `@ContributesTo(scope)` and threads
   * the hint pipeline accordingly.
   */
  public data class ContributionTarget(val contributingClassId: ClassId, val scope: ClassId)
}

/** FIR attribute to store metadata about a given generated injected class. */
public class GeneratedInjectClassData(public val hasConstructorParams: Boolean) {
  public object Attribute : FirDeclarationDataKey()
}

public var FirClass.metroGeneratedInjectClassData: GeneratedInjectClassData? by
  FirDeclarationDataRegistry.data(GeneratedInjectClassData.Attribute)
