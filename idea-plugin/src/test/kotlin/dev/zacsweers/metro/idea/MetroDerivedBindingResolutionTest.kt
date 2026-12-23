// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.idea

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.components.service
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import dev.zacsweers.metro.compiler.graph.explanation.BindingReason
import dev.zacsweers.metro.idea.index.MetroResolutionService
import dev.zacsweers.metro.idea.model.BindingIndex
import dev.zacsweers.metro.idea.model.GraphQueryContext
import dev.zacsweers.metro.idea.model.KaBinding
import dev.zacsweers.metro.idea.model.KaContextualTypeKey
import dev.zacsweers.metro.idea.navigation.metroEditorTargets
import dev.zacsweers.metro.idea.usages.metroUsageRelations
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty

/** Editor resolution of keys that generic `@Provides` and `@Binds` functions derive. */
class MetroDerivedBindingResolutionTest : BasePlatformTestCase() {

  override fun setUp() {
    super.setUp()
    project.enableImmediateAutomaticRefresh(testRootDisposable)
    project.setMetroOptions(DERIVED_BINDINGS_OPTION)
    module.addMetroRuntimeLibrary()
  }

  /** A configured fixture with its index and the single graph's query context. */
  private class Fixture(
    val file: KtFile,
    val index: BindingIndex,
    val queryContext: GraphQueryContext,
  ) {
    /** The bindings the graph accessor [name] resolves to. */
    fun bindingsFor(name: String): List<KaBinding> {
      val accessor = file.declarationsIncludingNested().property(name)
      val consumer = checkNotNull(index.consumerEntryAt(accessor)) { "No consumer for $name" }
      return index.bindingsFor(consumer, queryContext)
    }

    /** The single binding for accessor [name], which must come from a generic function. */
    fun derivedBindingFor(name: String): KaBinding {
      val binding = bindingsFor(name).single()
      assertNotNull("$name should be derived", binding.derivation)
      return binding
    }
  }

  private fun configure(source: String, graphName: String = "AppGraph"): Fixture {
    val file = myFixture.configureMetroFile(source)
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val graph = index.graphs.single { it.name == graphName }
    val queryContext = checkNotNull(index.queryContext(index.contextsFor(graph).single()))
    return Fixture(file, index, queryContext)
  }

  private fun KaBinding.declarationName(): String? {
    return (pointer.element as? KtNamedFunction)?.name
  }

  /** Dependency keys without the graph instance that graph-declared providers need. */
  private fun KaBinding.dependencyKeys(): List<String> {
    return dependencies.map { it.typeKey.renderedType }.filterNot { it == "test.AppGraph" }
  }

  fun testGenericContributionPriorityUsesSurvivingScopes() {
    val fixture =
      configure(
        """
        abstract class UserScope
        interface Cache<T>
        @Inject @ContributesBinding(AppScope::class)
        class Fallback<T> : Cache<T>
        @Inject @ContributesBinding(AppScope::class, priority = 1)
        class Preferred<U> : Cache<U>
        @ContributesTo(UserScope::class, replaces = [Preferred::class])
        interface RemovePreferred

        @DependencyGraph(AppScope::class)
        interface AppGraph { val base: Cache<String> }
        @DependencyGraph(AppScope::class, additionalScopes = [UserScope::class])
        interface Combined { val merged: Cache<String> }
        """,
      )

    assertEquals("Preferred", fixture.derivedBindingFor("base").implementationName)
    val merged = fixture.file.declarationsIncludingNested().property("merged")
    val consumer = checkNotNull(fixture.index.consumerEntryAt(merged))
    val bindings = fixture.index.resolveConsumer(consumer).uniformBindings.orEmpty()
    assertEquals(listOf("Fallback"), bindings.map { it.implementationName })
  }

  fun testGenericContributionPriorityIgnoresUninferredParameters() {
    val fixture =
      configure(
        """
        interface Cache<T>
        @Inject @ContributesBinding(AppScope::class)
        class Valid<T> : Cache<T>
        @Inject @ContributesBinding(AppScope::class, priority = 1)
        class Partial<K, V> : Cache<K>

        @DependencyGraph(AppScope::class)
        interface AppGraph { val cache: Cache<String> }
        """,
      )

    assertEquals("Valid", fixture.derivedBindingFor("cache").implementationName)
  }

  fun testDerivedKeyResolvesToGenericProvider() {
    val fixture =
      configure(
        """
        interface Encoder<T>
        class User

        @DependencyGraph
        interface AppGraph {
          val users: Encoder<List<User>>

          @Provides fun user(): Encoder<User> = error("unused")
          @Provides fun <T> list(element: Encoder<T>): Encoder<List<T>> = error("unused")
        }
        """,
      )

    val binding = fixture.derivedBindingFor("users")
    assertTrue(binding is KaBinding.Provided)
    assertEquals("list", binding.declarationName())
    assertEquals("test.Encoder<kotlin.collections.List<test.User>>", binding.typeKey.renderedType)
    assertEquals(listOf("test.Encoder<test.User>"), binding.dependencyKeys())
    assertEquals(
      listOf("T" to "test.User"),
      checkNotNull(binding.derivation).renderedTypeArguments(short = false),
    )
  }

  fun testNestedDerivationSubstitutesTheInnerKey() {
    val fixture =
      configure(
        """
        interface Encoder<T>

        @DependencyGraph
        interface AppGraph {
          val nested: Encoder<List<List<String>>>

          @Provides fun string(): Encoder<String> = error("unused")
          @Provides fun <T> list(element: Encoder<T>): Encoder<List<T>> = error("unused")
        }
        """,
      )

    val binding = fixture.derivedBindingFor("nested")
    assertEquals(
      listOf("test.Encoder<kotlin.collections.List<kotlin.String>>"),
      binding.dependencyKeys(),
    )
    val template = checkNotNull(binding.derivation).template
    val innerKey = binding.dependencies.last().typeKey
    val inner = fixture.index.derivedBindingFor(template, innerKey)
    assertEquals(listOf("test.Encoder<kotlin.String>"), checkNotNull(inner).dependencyKeys())
  }

  fun testNullableAndUnboundedPatternsFollowNullability() {
    val fixture =
      configure(
        """
        interface Encoder<T>
        interface Box<T>
        class User

        @DependencyGraph
        interface AppGraph {
          val nullableUser: Encoder<User?>
          val nullableBox: Box<String?>

          @Provides fun user(): Encoder<User> = error("unused")
          @Provides fun <T : Any> nullable(inner: Encoder<T>): Encoder<T?> = error("unused")
          @Provides fun <T> box(): Box<T> = error("unused")
        }
        """,
      )

    val nullable = fixture.derivedBindingFor("nullableUser")
    assertEquals("nullable", nullable.declarationName())
    assertEquals(listOf("test.Encoder<test.User>"), nullable.dependencyKeys())

    val box = fixture.derivedBindingFor("nullableBox")
    assertEquals(
      listOf("T" to "kotlin.String?"),
      checkNotNull(box.derivation).renderedTypeArguments(short = false),
    )
  }

  fun testBoundsDecideWhetherAProviderApplies() {
    val fixture =
      configure(
        """
        interface Box<T>
        interface Numbers<T>

        class Plain

        @DependencyGraph
        interface AppGraph {
          val box: Box<String>
          val nullableBox: Box<String?>
          val numbers: Numbers<Int>
          val notNumbers: Numbers<Plain>

          @Provides fun <T : Any> box(): Box<T> = error("unused")
          @Provides fun <T : Number> numbers(): Numbers<T> = error("unused")
        }
        """,
      )

    assertEquals("box", fixture.derivedBindingFor("box").declarationName())
    // A nullable argument breaks the non-null bound, so no binding applies.
    assertEquals(emptyList<KaBinding>(), fixture.bindingsFor("nullableBox"))
    // The supertypes recorded for `Int` include `Number`.
    val numbers = fixture.derivedBindingFor("numbers")
    assertTrue(checkNotNull(numbers.derivation).boundsVerified)
    // `Plain` isn't a `Number`, so the provider doesn't apply.
    assertEquals(emptyList<KaBinding>(), fixture.bindingsFor("notNumbers"))
  }

  fun testArgumentEditsRefreshDerivedBindingBounds() {
    checkBoundEdits("class X")
  }

  fun testBaseClassEditsRefreshDerivedBindingBounds() {
    myFixture.addFileToProject("test/X.kt", "package test\nclass X : Base()")
    checkBoundEdits("open class Base")
  }

  fun testProviderConstraintEditsRefreshDerivedBindingBounds() {
    // For a contravariant sink the bound's X must implement Marker.
    myFixture.addFileToProject("test/Sink.kt", "package test\ninterface Sink<in T>")
    checkBoundEdits("class X", argument = "Sink<Marker>", bound = "Sink<X>")
  }

  fun testAliasInputEditsRefreshDerivedBindingBounds() {
    checkBoundRefresh(
      """
      interface Parent
      interface Box<T> : Parent

      @DependencyGraph interface AppGraph {
        val parent: Parent
        @Binds fun alias(box: Box<X>): Parent
        @Provides fun <T : Marker> provideBox(): Box<T> = error("unused")
      }
      """,
    )
  }

  fun testIncludedContainerInputEditsRefreshDerivedBindingBounds() {
    checkBoundRefresh(
      """
      interface Box<T>

      @BindingContainer interface Inputs<T> {
        @Provides fun label(box: Box<T>): String = "label"
      }

      @DependencyGraph interface AppGraph {
        val label: String
        @Provides fun <T : Marker> provideBox(): Box<T> = error("unused")

        @DependencyGraph.Factory interface Factory {
          fun create(@Includes inputs: Inputs<X>): AppGraph
        }
      }
      """,
    )
  }

  fun testGraphInjectorEditsRefreshDerivedBindingBounds() {
    checkBoundRefresh(
      """
      interface Box<T>

      class Target<T> {
        @Inject lateinit var box: Box<T>
      }

      @DependencyGraph interface AppGraph {
        fun inject(target: Target<X>)
        @Provides fun <T : Marker> provideBox(): Box<T> = error("unused")
      }
      """,
    )
  }

  fun testAssistedFactoryEditsRefreshDerivedBindingBounds() {
    checkBoundRefresh(
      """
      interface Box<T>
      class Target<T> @AssistedInject constructor(@Assisted val id: String, val box: Box<T>)

      @AssistedFactory interface Factory {
        fun create(id: String): Target<X>
      }

      @DependencyGraph interface AppGraph {
        val factory: Factory
        @Provides fun <T : Marker> provideBox(): Box<T> = error("unused")
      }
      """,
    ) { index ->
      val factory = index.bindings.filterIsInstance<KaBinding.AssistedFactory>().single()
      index.boxBindingsFor(factory.targetConstructorDependencies.single())
    }
  }

  fun testOptionalBindingEditsRefreshDerivedBindingBounds() {
    project.setMetroOptions(DERIVED_BINDINGS_OPTION, "enable-dagger-runtime-interop" to "true")
    myFixture.addFileToProject(
      "dagger/BindsOptionalOf.kt",
      "package dagger\nannotation class BindsOptionalOf",
    )
    checkBoundRefresh(
      """
      interface Box<T>

      @BindingContainer interface Bindings {
        @dagger.BindsOptionalOf fun optionalBox(): Box<X>
      }

      @DependencyGraph(bindingContainers = [Bindings::class]) interface AppGraph {
        @Provides fun <T : Marker> provideBox(): Box<T> = error("unused")
      }
      """,
    ) { index ->
      // The wrapper keeps its dependency even when no consumer requests the optional.
      val wrapper = index.bindings.filterIsInstance<KaBinding.CustomWrapper>().single()
      index.boxBindingsFor(wrapper.dependencies.single())
    }
  }

  /** A factory or wrapper dependency has a key but no standalone consumer. */
  private fun BindingIndex.boxBindingsFor(dependency: KaContextualTypeKey): List<KaBinding> {
    val provider = bindings.single { it.declarationName() == "provideBox" }
    return listOfNotNull(derivedBindingFor(provider, dependency.typeKey))
  }

  /** Select the substituted request even when the file also contains a generic container. */
  private fun bindingsForBoxOfX(index: BindingIndex): List<KaBinding> {
    val request = index.consumers.single { it.key.renderedType == "test.Box<test.X>" }
    return index.resolveConsumer(request).uniformBindings.orEmpty()
  }

  private fun checkBoundEdits(
    declaration: String,
    argument: String = "X",
    bound: String = "Marker",
  ) {
    checkBoundRefresh(
      """
      interface Box<T>

      @DependencyGraph
      interface AppGraph {
        val box: Box<$argument>
        @Provides fun <T : $bound> provideBox(): Box<T> = error("unused")
      }
      """,
      declaration,
    ) { index ->
      val request = index.consumers.single()
      index.resolveConsumer(request).uniformBindings.orEmpty()
    }
  }

  /** X appears only as a type argument. Its source has no Metro annotations. */
  private fun checkBoundRefresh(
    source: String,
    declaration: String = "class X",
    resolve: (BindingIndex) -> List<KaBinding> = ::bindingsForBoxOfX,
  ) {
    val original = "package test\n$declaration"
    val type = myFixture.addFileToProject("test/Argument.kt", original)
    val fixture = configure("interface Marker\n$source")
    assertEquals(emptyList<KaBinding>(), resolve(fixture.index))

    val documents = PsiDocumentManager.getInstance(project)
    val document = checkNotNull(documents.getDocument(type))
    val service = project.service<MetroResolutionService>()

    fun bindingsAfterEdit(text: String): List<String?> {
      WriteCommandAction.runWriteCommandAction(project) { document.setText(text) }
      documents.commitAllDocuments()
      return resolve(service.awaitIndex(fixture.file)).map { it.declarationName() }
    }

    assertEquals(listOf("provideBox"), bindingsAfterEdit("$original : Marker"))
    assertTrue(bindingsAfterEdit(original).isEmpty())
  }

  fun testBoundsWithTypeParametersAndVarianceAreChecked() {
    val fixture =
      configure(
        """
        interface Sorted<T>
        interface Converter<A, B>
        interface Totals<T>

        class Version(val value: Int) : Comparable<Version> {
          override fun compareTo(other: Version): Int = value.compareTo(other.value)
        }

        class Plain

        @DependencyGraph
        interface AppGraph {
          val versions: Sorted<Version>
          val plain: Sorted<Plain>
          val upcast: Converter<Int, Number>
          val notUpcast: Converter<Plain, Number>
          val intTotals: Totals<List<Int>>
          val plainTotals: Totals<List<Plain>>

          @Provides fun <T : Comparable<T>> sorted(): Sorted<T> = error("unused")
          @Provides fun <A, B : A> upcast(): Converter<B, A> = error("unused")
          @Provides fun <T : List<Number>> totals(): Totals<T> = error("unused")
        }
        """,
      )

    // The argument is substituted into the bound before the check.
    assertTrue(checkNotNull(fixture.derivedBindingFor("versions").derivation).boundsVerified)
    assertEquals(emptyList<KaBinding>(), fixture.bindingsFor("plain"))
    // A bound can be another type parameter, which is checked as its argument.
    assertTrue(checkNotNull(fixture.derivedBindingFor("upcast").derivation).boundsVerified)
    assertEquals(emptyList<KaBinding>(), fixture.bindingsFor("notUpcast"))
    // `List` is covariant, so its element types are compared as subtypes.
    assertTrue(checkNotNull(fixture.derivedBindingFor("intTotals").derivation).boundsVerified)
    assertEquals(emptyList<KaBinding>(), fixture.bindingsFor("plainTotals"))
  }

  fun testMostSpecificProviderWinsAndTheOtherIsLessSpecific() {
    val fixture =
      configure(
        """
        interface Encoder<T>

        @DependencyGraph
        interface AppGraph {
          val strings: Encoder<List<String>>

          @Provides fun string(): Encoder<String> = error("unused")
          @Provides fun <T> any(): Encoder<T> = error("unused")
          @Provides fun <T> list(element: Encoder<T>): Encoder<List<T>> = error("unused")
        }
        """,
      )

    assertEquals("list", fixture.derivedBindingFor("strings").declarationName())

    val accessor = fixture.file.declarationsIncludingNested().property("strings")
    val consumer = checkNotNull(fixture.index.consumerEntryAt(accessor))
    val explanation =
      fixture.index.withResolutionSession { session ->
        fixture.index.explainBindings(session, consumer, fixture.queryContext)
      }
    val selected = explanation.candidates.single { it.selected }
    assertEquals(BindingReason.SELECTED_DERIVED, selected.reasonCode)
    assertEquals(
      listOf("Derived from `test.AppGraph.list` with `T = kotlin.String`."),
      selected.details,
    )
    val rejected = explanation.candidates.single { it.reasonCode == BindingReason.LESS_SPECIFIC }
    assertEquals("any", rejected.binding.declarationName())
    assertEquals(listOf("list"), rejected.relatedBindings.map { it.declarationName() })
  }

  fun testExactBindingWinsOverGenericProvider() {
    val fixture =
      configure(
        """
        interface Encoder<T>

        @DependencyGraph
        interface AppGraph {
          val strings: Encoder<List<String>>

          @Provides fun strings(): Encoder<List<String>> = error("unused")
          @Provides fun <T> list(element: Encoder<T>): Encoder<List<T>> = error("unused")
        }
        """,
      )

    val binding = fixture.bindingsFor("strings").single()
    assertNull(binding.derivation)
    assertEquals("strings", binding.declarationName())
  }

  fun testInjectClassIsUsedWhenNoPatternMatches() {
    val fixture =
      configure(
        """
        @Inject class Holder<T>

        @DependencyGraph
        interface AppGraph {
          val holder: Holder<String>

          @Provides fun <T> listHolder(): Holder<List<T>> = error("unused")
        }
        """,
      )

    assertTrue(fixture.bindingsFor("holder").single() is KaBinding.ConstructorInjected)
  }

  fun testQualifiedGenericProviderOnlyServesItsQualifier() {
    val fixture =
      configure(
        """
        interface Encoder<T>

        @DependencyGraph
        interface AppGraph {
          @Named("pretty") val pretty: Encoder<String>
          val plain: Encoder<String>

          @Named("pretty") @Provides fun <T> pretty(): Encoder<T> = error("unused")
        }
        """,
      )

    assertEquals("pretty", fixture.derivedBindingFor("pretty").declarationName())
    assertEquals(emptyList<KaBinding>(), fixture.bindingsFor("plain"))
  }

  fun testGenericBindsAliasesTheSubstitutedImplementation() {
    val fixture =
      configure(
        """
        interface Cache<T>
        @Inject class LruCache<T> : Cache<T>

        @DependencyGraph
        interface AppGraph {
          val cache: Cache<String>

          @Binds fun <T> lru(impl: LruCache<T>): Cache<T>
        }
        """,
      )

    val binding = fixture.derivedBindingFor("cache")
    assertTrue(binding is KaBinding.Alias)
    assertEquals("lru", binding.declarationName())
    assertEquals(
      "test.LruCache<kotlin.String>",
      (binding as KaBinding.Alias).consumedKey?.typeKey?.renderedType,
    )
  }

  /** A star in a return type matches only a star, and a type variable never binds a star. */
  fun testStarProjectionsMatchOnlyStars() {
    val fixture =
      configure(
        """
        interface Encoder<T>
        interface IThing<A, B>
        class Thing<A, B> : IThing<A, B>

        @DependencyGraph
        interface AppGraph {
          val thing: Thing<String, *>
          val iThing: IThing<String, *>
          val listOfMaps: Encoder<List<Map<String, *>>>
          val listOfStars: Encoder<List<*>>

          @Provides fun <T> thing(): Thing<T, *> = error("unused")
          @Binds fun <T> Thing<T, *>.asIThing(): IThing<T, *>
          @Provides fun mapEncoder(): Encoder<Map<String, *>> = error("unused")
          @Provides fun <T> list(element: Encoder<T>): Encoder<List<T>> = error("unused")
        }
        """,
      )

    assertEquals("thing", fixture.derivedBindingFor("thing").declarationName())

    val alias = fixture.derivedBindingFor("iThing")
    assertTrue(alias is KaBinding.Alias)
    assertEquals(
      "test.Thing<kotlin.String, *>",
      (alias as KaBinding.Alias).consumedKey?.typeKey?.renderedType,
    )

    val listOfMaps = fixture.derivedBindingFor("listOfMaps")
    assertEquals("list", listOfMaps.declarationName())
    assertEquals(
      listOf("T" to "kotlin.collections.Map<kotlin.String, *>"),
      checkNotNull(listOfMaps.derivation).renderedTypeArguments(short = false),
    )

    // `list` can't bind `T` to a star, so nothing provides this key.
    assertEquals(emptyList<KaBinding>(), fixture.bindingsFor("listOfStars"))
  }

  /**
   * A star has no type for a generic `@Inject` class's type parameter, so the class doesn't apply.
   */
  fun testStarProjectedKeyDoesNotUseGenericInjectClass() {
    val fixture =
      configure(
        """
        @Inject class Thing<A, B>(val value: B)
        @Inject class Holder<T>

        @DependencyGraph
        interface AppGraph {
          val thing: Thing<String, *>
          val holder: Holder<*>
          val concrete: Holder<String>
        }
        """,
      )

    assertEquals(emptyList<KaBinding>(), fixture.bindingsFor("thing"))
    assertEquals(emptyList<KaBinding>(), fixture.bindingsFor("holder"))
    assertTrue(fixture.bindingsFor("concrete").single() is KaBinding.ConstructorInjected)
  }

  fun testTypeAliasInRequestedTypeIsExpandedBeforeMatching() {
    val fixture =
      configure(
        """
        interface Encoder<T>
        class User
        typealias Users = List<User>

        @DependencyGraph
        interface AppGraph {
          val users: Encoder<Users>

          @Provides fun user(): Encoder<User> = error("unused")
          @Provides fun <T> list(element: Encoder<T>): Encoder<List<T>> = error("unused")
        }
        """,
      )

    val binding = fixture.derivedBindingFor("users")
    assertEquals(listOf("test.Encoder<test.User>"), binding.dependencyKeys())
  }

  fun testConsumersOfDerivedKeysAreUsagesOfTheGenericProvider() {
    val fixture =
      configure(
        """
        interface Encoder<T>
        class User

        @DependencyGraph
        interface AppGraph {
          val users: Encoder<List<User>>
          val strings: Encoder<List<String>>
          val user: Encoder<User>

          @Provides fun user(): Encoder<User> = error("unused")
          @Provides fun string(): Encoder<String> = error("unused")
          @Provides fun <T> list(element: Encoder<T>): Encoder<List<T>> = error("unused")
        }
        """,
      )

    val list = fixture.file.declarationsIncludingNested().function("list")
    val templates = fixture.index.bindingEntriesAt(list)
    assertEquals(1, templates.size)
    val consumers = fixture.index.consumersFor(templates)
    assertEquals(
      setOf("users", "strings"),
      consumers.mapTo(mutableSetOf()) { (it.pointer.element as? KtProperty)?.name },
    )
  }

  fun testCollectionReverseUsagesIncludeOnlyRequestsThatUseTheGenericProvider() {
    val fixture =
      configure(
        """
        @DependencyGraph interface AppGraph {
          @Provides fun <T> fallbackSet(): Set<T> = emptySet()
          @Provides fun <T> fallbackMap(): Map<String, T> = emptyMap()
          @Provides @IntoSet fun string(): String = "a"
          val ints: Set<Int>
          val strings: Set<String>
          val byName: Map<String, Int>
        }
        """,
      )
    val declarations = fixture.file.declarationsIncludingNested()

    for ((consumerName, providerName) in
      listOf("ints" to "fallbackSet", "byName" to "fallbackMap")) {
      val consumer = declarations.property(consumerName)
      val provider = declarations.function(providerName)
      assertEquals(provider, fixture.index.metroUsageRelations(consumer, null).single().declaration)
      assertEquals(consumer, fixture.index.metroUsageRelations(provider, null).single().declaration)
    }
  }

  fun testPinnedReverseUsagesResolveToTheGenericDeclaration() {
    val fixture =
      configure(
        """
        interface Box<T>
        @DependencyGraph interface AppGraph {
          val value: Box<String>
          @Provides fun <T> box(): Box<T> = error("unused")
        }
        """,
      )
    val declarations = fixture.file.declarationsIncludingNested()
    val provider = declarations.function("box")
    val consumer = declarations.property("value")
    val path = fixture.queryContext.graphContext.path
    val usages =
      checkNotNull(fixture.file.awaitMetroPresentation().declaration(provider)?.reverseUsage)

    assertEquals(consumer, usages.consumersFor(path).single().pointer.element)
    assertEquals(consumer, fixture.index.metroUsageRelations(provider, path).single().declaration)
  }

  fun testRevealForDerivedBindingTargetsTheGenericBrowserRow() {
    val fixture =
      configure(
        """
        interface Box<T>
        @DependencyGraph interface AppGraph {
          val value: Box<String>
          @Provides fun <T> box(): Box<T> = error("unused")
        }
        """,
      )
    val declarations = fixture.file.declarationsIncludingNested()
    val offset = declarations.property("value").textOffset
    val targets = metroEditorTargets(fixture.index, fixture.file, offset, null)
    val target = checkNotNull(targets.reveal.single().binding)
    val rows = fixture.index.createResolutionSession().bindingsInContext(fixture.queryContext)

    assertEquals(declarations.function("box"), target.pointer.element)
    assertTrue(rows.any { it.pointer == target.pointer && it.typeKey == target.key })
  }

  fun testGraphlessReverseUsagesIgnoreDisabledGenericProviders() {
    project.setMetroOptions()
    val file =
      myFixture.configureMetroFile(
        """
        interface Box<T>
        @BindingContainer object Bindings {
          @Provides fun <T> box(): Box<T> = error("unused")
        }
        @Inject class Target(val dependency: Box<Int>)
        """,
      )
    val index = project.service<MetroResolutionService>().awaitIndex(file)
    val provider = index.bindingEntriesAt(file.declarationsIncludingNested().function("box"))

    assertTrue(index.consumersFor(provider).isEmpty())
  }

  fun testGenericProvidersAreIgnoredWhenDerivedBindingsAreDisabled() {
    project.setMetroOptions()
    val fixture =
      configure(
        """
        interface Encoder<T>

        @DependencyGraph
        interface AppGraph {
          val strings: Encoder<List<String>>

          @Provides fun string(): Encoder<String> = error("unused")
          @Provides fun <T> list(element: Encoder<T>): Encoder<List<T>> = error("unused")
        }
        """,
      )

    assertEquals(emptyList<KaBinding>(), fixture.bindingsFor("strings"))
  }

  companion object {
    val DERIVED_BINDINGS_OPTION = "enable-derived-bindings" to "true"
  }
}
