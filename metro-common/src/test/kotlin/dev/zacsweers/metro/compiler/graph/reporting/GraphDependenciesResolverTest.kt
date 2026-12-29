// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.graph.reporting

import com.google.common.truth.Truth.assertThat
import dev.zacsweers.metro.compiler.graph.identity.AnnotationIdentity
import dev.zacsweers.metro.compiler.graph.identity.AnnotationValueIdentity
import dev.zacsweers.metro.compiler.graph.identity.AnnotationValueIdentity.Absent
import dev.zacsweers.metro.compiler.graph.identity.AnnotationValueIdentity.Constant
import dev.zacsweers.metro.compiler.graph.identity.ConstantKind
import dev.zacsweers.metro.compiler.graph.identity.Nullability
import dev.zacsweers.metro.compiler.graph.identity.ProjectionVariance
import dev.zacsweers.metro.compiler.graph.identity.TypeArgumentIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeIdentity
import dev.zacsweers.metro.compiler.graph.identity.TypeKeyIdentity
import dev.zacsweers.metro.gradle.analysis.BindingMetadata
import dev.zacsweers.metro.gradle.analysis.DependencyMetadata
import dev.zacsweers.metro.gradle.analysis.GraphMetadata
import kotlin.test.assertFailsWith
import org.junit.Test

private const val APP_SCOPE = "@dev.zacsweers.metro.SingleIn(dev.zacsweers.metro.AppScope::class)"

private fun argument(id: String) =
  TypeArgumentIdentity.Projection(ProjectionVariance.Invariant, TypeIdentity.Class(id))

private val stringSet =
  TypeKeyIdentity(TypeIdentity.Class("kotlin/collections/Set", listOf(argument("kotlin/String"))))

class GraphDependenciesResolverTest {
  @Test
  fun `a three level chain re-exposes what the grandchild takes from the root`() {
    val root = rootGraph("Root") { provided("Clock", "Root") }
    val middle =
      extensionGraph("Middle", root) {
        parentInstance(root)
        fromParent("Cache", root)
        accessor("Cache", "cache")
      }
    val leaf =
      extensionGraph("Leaf", middle) {
        parentInstance(root)
        parentInstance(middle)
        injected("Consumer", "Cache", "Clock")
        fromParent("Cache", root)
        provided("Clock", "Root", inheritedFrom = "Root")
        accessor("Consumer", "consumer")
      }

    val spec = resolve(listOf(root, middle, leaf), "Middle")

    assertThat(spec.accessors.map { it.summary() })
      .containsExactly("Cache cache owners=[Root]", "Clock clock owners=[Root] descendant")
      .inOrder()
  }

  @Test
  fun `owners in a package match by their dotted names`() {
    val root = rootGraph("Root", packageName = "pkg") { injected("pkg/Clock") }
    val middle = extensionGraph("pkg/Middle", root) { parentInstance(root) }
    val leaf =
      extensionGraph("pkg/Leaf", middle) {
        parentInstance(root)
        parentInstance(middle)
        injected("pkg/Consumer", "pkg/Thing", "pkg/Clock")
        provided("pkg/Thing", middle.key, "pkg/Clock", inheritedFrom = "pkg.Middle")
        fromParent("pkg/Clock", root)
        accessor("pkg/Consumer", "consumer")
      }
    val graphs = listOf(root, middle, leaf)

    val leafSpec = resolve(graphs, "pkg.Leaf")
    val middleSpec = resolve(graphs, "pkg.Middle")

    assertThat(leafSpec.parents.map { it.graph }).containsExactly("pkg.Middle")
    assertThat(leafSpec.accessors.map { it.summary() })
      .containsExactly("pkg/Clock clock owners=[pkg.Root]", "pkg/Thing thing owners=[pkg.Middle]")
      .inOrder()
    assertThat(middleSpec.accessors.map { it.summary() })
      .containsExactly("pkg/Clock clock owners=[pkg.Root] descendant")
    assertThat(middleSpec.notes).isEmpty()
  }

  @Test
  fun `an owner name that matches no report adds a note`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        fromParent("Cache", root, ownerGraph = "Ghost")
        accessor("Cache", "cache")
      }

    val spec = resolve(listOf(root, child), "Child")

    assertThat(spec.accessors).isEmpty()
    assertThat(spec.notes)
      .containsExactly(
        "Root.Impl.ChildImpl names Ghost as the owner of Cache, but no ancestor report matches " +
          "that name. The binding is treated as the extension's own.",
      )
  }

  @Test
  fun `a descendant's binding scoped to the target walks on in the target`() {
    val root = rootGraph("Root") { injected("Cache", scope = APP_SCOPE) }
    val middle =
      extensionGraph("Middle", root) {
        parentInstance(root)
        fromParent("Cache", root)
        provided("Store", "Cache", "Middle", scope = "@MiddleScope")
      }
    val leaf =
      extensionGraph("Leaf", middle) {
        parentInstance(middle)
        fromParent("Store", middle)
        accessor("Store", "store")
      }

    val spec = resolve(listOf(root, middle, leaf), "Middle")

    assertThat(spec.accessors.map { it.summary() })
      .containsExactly("Cache cache owners=[Root] scope=$APP_SCOPE descendant")
  }

  @Test
  fun `the extension's own includes and bound instances aren't exposed`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        injected("Consumer", "Api", "Input")
        fromIncludes("Api", "ApiGraph")
        binding(
          BindingMetadata(
            key = "Input",
            bindingKind = "BoundInstance",
            isScoped = false,
            nameHint = "input",
            dependencies = emptyList(),
            isGraphInput = true,
          ),
        )
        accessor("Consumer", "consumer")
      }

    val spec = resolve(listOf(root, child), "Child")

    assertThat(spec.accessors).isEmpty()
    assertThat(spec.notes).isEmpty()
  }

  @Test
  fun `missing dependency entries are skipped`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        injected("Consumer", "UnusedDefault", "Cache")
        fromParent("Cache", root)
        accessor("Consumer", "consumer")
      }

    val spec = resolve(listOf(root, child), "Child")

    assertThat(spec.accessors.map { it.key.encoded }).containsExactly("Cache")
  }

  @Test
  fun `injectors, lifecycle callbacks and assisted factories are roots`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        binding(
          BindingMetadata(
            key = "dev/zacsweers/metro/MembersInjector<Target>",
            bindingKind = "MembersInjected",
            isScoped = false,
            nameHint = "TargetMembersInjector",
            dependencies = listOf(DependencyMetadata("Cache", false)),
          ),
        )
        fromParent("Cache", root)
        fromParent("Clock", root)
        injector("dev/zacsweers/metro/MembersInjector<Target>", "inject")
        onClose("Clock")
        fromParent("Logger", root)
        assistedFactory("Screen", "Logger")
      }

    val spec = resolve(listOf(root, child), "Child")

    assertThat(spec.accessors.map { it.key.encoded })
      .containsExactly("Cache", "Clock", "Logger")
      .inOrder()
  }

  @Test
  fun `assisted factory targets contribute their dependencies`() {
    val root = rootGraph("Root") { provided("Analytics", "Root") }
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        assistedFactory("Presenter.Factory", "Presenter", "Analytics", "Database")
        provided("Analytics", "Root", inheritedFrom = "Root")
        fromParent("Database", root)
        accessor("Presenter.Factory", "presenterFactory")
      }

    val spec = resolve(listOf(root, child), "Child")

    assertThat(spec.accessors.map { it.key.encoded })
      .containsExactly("Analytics", "Database")
      .inOrder()
  }

  @Test
  fun `accessors keep the qualifier's parameter names`() {
    val tags = tagsKey(stringValue("main"), "a", "b")
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        provided(tags, inheritedFrom = "Root", qualifierParameters = listOf("group", "values"))
        accessor(tags.encoded, "tagged")
      }

    val accessor = resolve(listOf(root, child), "Child").accessors.single()

    assertThat(accessor.name).isEqualTo("tagsInt")
    assertThat(accessor.qualifierParameters).containsExactly("group", "values").inOrder()
  }

  @Test
  fun `a qualifier with a default can name a later argument`() {
    val key = tagsKey(Absent, "a")
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        provided(key, inheritedFrom = "Root", qualifierParameters = listOf("group", "values"))
        accessor(key.encoded, "tagged")
      }

    assertThat(resolve(listOf(root, child), "Child").accessors.single().key).isEqualTo(key)
  }

  @Test
  fun `an inherited provider needs the child's empty multibinding`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        multibinding(stringSet)
        provided("Service", stringSet.encoded, inheritedFrom = "Root")
        accessor("Service", "service")
      }

    val service = resolve(listOf(root, child), "Child").accessors.single()
    assertThat(service.notes.single()).contains("depends on `$stringSet`")
  }

  @Test
  fun `a multibinding with only parent contributions is exposed`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        provided(element("a"), "Root", inheritedFrom = "Root")
        provided(element("b"), inheritedFrom = "Root")
        multibinding(stringSet, element("a"), element("b"))
        accessor(stringSet.encoded, "strings")
      }

    val spec = resolve(listOf(root, child), "Child")

    assertThat(spec.accessors.map { it.summary() })
      .containsExactly("$stringSet setOfString owners=[Root]")
  }

  @Test
  fun `a mixed multibinding gets a note and the child's contributions are walked`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        provided(element("parent"), inheritedFrom = "Root")
        provided(element("child"), "Cache")
        fromParent("Cache", root)
        multibinding(stringSet, element("parent"), element("child"))
        accessor(stringSet.encoded, "strings")
      }

    val spec = resolve(listOf(root, child), "Child")

    assertThat(spec.accessors.map { it.key.encoded }).containsExactly("Cache")
    assertThat(spec.notes)
      .containsExactly(
        "Both `Root` and `Child` contribute to `$stringSet`. A graph can't include the whole " +
          "collection and also contribute to it, so move the contributions from `Root` into the " +
          "standalone graph.",
      )
  }

  @Test
  fun `a parent contribution that needs a child binding gets a note`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        provided(element("parent"), "Root", "Config", inheritedFrom = "Root")
        provided("Config")
        multibinding(stringSet, element("parent"))
        accessor(stringSet.encoded, "strings")
      }

    val accessor = resolve(listOf(root, child), "Child").accessors.single()

    assertThat(accessor.key.encoded).isEqualTo(stringSet.encoded)
    assertThat(accessor.notes.single())
      .endsWith(
        "depends on `Config`, which `Child` provides itself. `Root` must provide it too, or " +
          "move the contribution into the standalone graph.",
      )
  }

  @Test
  fun `injected ancestor graphs are exposed with a note`() {
    val root = rootGraph("Root")
    val middle = extensionGraph("Middle", root) { parentInstance(root) }
    val leaf =
      extensionGraph("Leaf", middle) {
        parentInstance(root)
        parentInstance(middle)
        // Extensions reach their parent's graph instance through a synthetic alias.
        alias("Middle", middle.key, isSynthetic = true)
        injected("Consumer", "Root", "Middle")
        accessor("Consumer", "consumer")
      }

    val spec = resolve(listOf(root, middle, leaf), "Leaf")

    assertThat(spec.accessors.map { it.summary() })
      .containsExactly("Middle middle owners=[Middle]", "Root root owners=[Root]")
      .inOrder()
    assertThat(spec.accessors.first().notes)
      .containsExactly(
        "`Leaf` injects the `Middle` graph itself. Consider injecting the bindings it uses.",
      )
  }

  @Test
  fun `an inherited provider whose dependency the child owns gets a note`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        injected("Consumer", "Foo", "Baz", "Logger")
        // Foo needs Bar, which the child overrides. Baz needs Foo, so it's affected too.
        provided("Foo", "Root", "Bar", inheritedFrom = "Root")
        provided("Baz", "Root", "Foo", inheritedFrom = "Root")
        provided("Bar")
        // An unscoped constructor-injected class builds the same way in the parent.
        alias("Logger", "RealLogger", inheritedFrom = "Root")
        injected("RealLogger", "Clock")
        fromParent("Clock", root)
        accessor("Consumer", "consumer")
      }

    val spec = resolve(listOf(root, child), "Child")

    // The parent builds RealLogger for Logger, so the child doesn't need Clock.
    assertThat(spec.accessors.map { "${it.name} ${it.notes}" })
      .containsExactly(
        "baz [$BAR_NOTE]",
        "foo [$BAR_NOTE]",
        "logger []",
      )
      .inOrder()
  }

  @Test
  fun `a scoped child class gets a note on the inherited provider`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        provided("Foo", "Root", "Session", inheritedFrom = "Root")
        injected("Session", scope = "@ChildScope")
        accessor("Foo", "foo")
      }

    val accessor = resolve(listOf(root, child), "Child").accessors.single()

    assertThat(accessor.notes.single()).contains("depends on `Session`")
  }

  @Test
  fun `an extension with several parents unions their bindings`() {
    val left = rootGraph("LeftGraph") { accessor("Cache", "cache") }
    val right = rootGraph("RightGraph") { accessor("Cache", "getCache", isProperty = false) }
    val leftChild =
      extensionGraph("ChildGraph", left) {
        parentInstance(left)
        injected("Consumer", "Cache", "Clock")
        fromParent("Cache", left)
        provided("Clock", "LeftGraph", inheritedFrom = "LeftGraph")
        accessor("Consumer", "consumer")
      }
    val rightChild =
      extensionGraph("ChildGraph", right) {
        parentInstance(right)
        injected("Consumer", "Cache", "Clock")
        provided("Cache", "RightGraph", inheritedFrom = "RightGraph")
        fromParent("Clock", right)
        accessor("Consumer", "consumer")
      }

    val resolver = GraphDependenciesResolver(listOf(left, right, leftChild, rightChild))
    val spec = resolver.resolve(resolver.matchingExtensions("ChildGraph").single())

    assertThat(resolver.extensionTypes.map { it.fqName }).containsExactly("ChildGraph")
    assertThat(spec.parents.map { it.graph }).containsExactly("LeftGraph", "RightGraph").inOrder()
    assertThat(spec.accessors.map { it.summary() })
      .containsExactly(
        "Cache cache owners=[LeftGraph, RightGraph] overrides",
        "Clock clock owners=[LeftGraph, RightGraph]",
      )
      .inOrder()
    assertThat(spec.notes)
      .containsExactly(
        "ChildGraph has 2 parent graphs (LeftGraph, RightGraph). Each parent must implement the " +
          "interface.",
        "Parents declare Cache with different accessors (val cache, fun getCache()). The " +
          "interface uses val cache.",
      )
      .inOrder()
  }

  @Test
  fun `keys a generated interface can't spell get notes`() {
    val root = rootGraph("Root")
    val list = TypeIdentity.Class("java/util/List")
    val keys =
      listOf(
        TypeKeyIdentity(TypeIdentity.TypeParameter("Holder", 0, "T")),
        TypeKeyIdentity(TypeIdentity.Flexible(list, list.copy(nullability = Nullability.Nullable))),
        TypeKeyIdentity(TypeIdentity.Class("Foo"), AnnotationIdentity("Q", listOf(Absent))),
      )
    val child =
      extensionGraph("Child", root) {
        for (key in keys) {
          fromParent(key, root)
          accessor(key.encoded)
        }
      }

    val spec = resolve(listOf(root, child), "Child")

    assertThat(spec.accessors).isEmpty()
    assertThat(spec.notes)
      .containsExactly(
        inexpressibleNote("#Holder:0:T", "a type parameter"),
        inexpressibleNote("(java/util/List..java/util/List?)", "a platform type"),
        inexpressibleNote("@Q(_) Foo", "a qualifier argument with no value"),
      )
  }

  @Test
  fun `inherited parent roots aren't the extension's roots`() {
    val root = rootGraph("Root")
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        fromParent("Cache", root)
        accessor("Cache", "cache", isInherited = true)
      }

    val spec = resolve(listOf(root, child), "Child")

    assertThat(spec.accessors).isEmpty()
  }

  @Test
  fun `names are reused from parents and kept unique`() {
    val root =
      rootGraph("Root") {
        accessor("Cache", "cache", wrapperType = "Provider")
        accessor("Clock", "currentClock", isProperty = false)
        accessor("Unrelated", "foo")
        injector("dev/zacsweers/metro/MembersInjector<Target>", "inject")
      }
    val child =
      extensionGraph("Child", root) {
        parentInstance(root)
        injected("Consumer", "Cache", "Clock", "a/Foo", "b/Foo", "Inject")
        fromParent("Cache", root)
        fromParent("Clock", root)
        fromParent("a/Foo", root)
        fromParent("b/Foo", root)
        fromParent("Inject", root)
        accessor("Consumer", "consumer")
      }

    val spec = resolve(listOf(root, child), "Child")

    assertThat(spec.accessors.map { it.summary() })
      .containsExactly(
        // A wrapped parent accessor can't be overridden with an unwrapped type.
        "Cache cache2 owners=[Root]",
        "Clock currentClock() owners=[Root] overrides",
        "Inject inject2 owners=[Root]",
        "a/Foo foo2 owners=[Root]",
        "b/Foo foo3 owners=[Root]",
      )
      .inOrder()
  }

  @Test
  fun `a suspend parent accessor cannot supply a synchronous dependency`() {
    val root =
      rootGraph("Root") {
        accessor("Cache", "cache", isProperty = false, isSuspend = true)
      }
    val child =
      extensionGraph("Child", root) {
        fromParent("Cache", root)
        accessor("Cache", "cache")
      }

    val accessor = resolve(listOf(root, child), "Child").accessors.single()
    assertThat(accessor.name).isEqualTo("cache2")
    assertThat(accessor.isProperty).isTrue()
    assertThat(accessor.isSuspend).isFalse()
  }

  @Test
  fun `a name used for different keys across parents cannot be reused`() {
    val parents =
      listOf(
        rootGraph("Left") { accessor("Cache", "data") },
        rootGraph("Right") { accessor("Clock", "data") },
      )
    val children = parents.map { parent ->
      extensionGraph("Child", parent) {
        fromParent("Cache", parent)
        fromParent("Clock", parent)
        accessor("Cache", "cache")
        accessor("Clock", "clock")
      }
    }

    val spec = resolve(parents + children, "Child")
    assertThat(spec.accessors.map { it.name }).containsExactly("cache", "clock")
  }

  @Test
  fun `derived names follow the compiler's name hints`() {
    val map =
      TypeIdentity.Class(
        "kotlin/collections/Map",
        listOf(argument("kotlin/String"), argument("kotlin/Int")),
      )
    val list = TypeIdentity.Class("kotlin/collections/List", listOf(TypeArgumentIdentity.Star))
    val string = TypeIdentity.Class("kotlin/String")
    val named = AnnotationIdentity("dev/zacsweers/metro/Named", listOf(stringValue("api-url")))
    val numeric = AnnotationIdentity("javax/inject/Named", listOf(stringValue("1st")))
    val forUser = AnnotationIdentity("com/example/ForUser", listOf(Constant(ConstantKind.Int, "1")))

    assertThat(TypeKeyIdentity(map).derivedAccessorName()).isEqualTo("mapOfStringAndInt")
    assertThat(TypeKeyIdentity(list).derivedAccessorName()).isEqualTo("listOfStar")
    assertThat(classKey("com/example/Presenter.Factory").derivedAccessorName())
      .isEqualTo("presenterFactory")
    assertThat(classKey("URLCache").derivedAccessorName()).isEqualTo("urlCache")
    assertThat(classKey("IO").derivedAccessorName()).isEqualTo("io")
    assertThat(
        TypeKeyIdentity(string.copy(nullability = Nullability.Nullable)).derivedAccessorName(),
      )
      .isEqualTo("string")
    assertThat(TypeKeyIdentity(string, named).derivedAccessorName()).isEqualTo("apiUrlString")
    assertThat(TypeKeyIdentity(string, numeric).derivedAccessorName()).isEqualTo("namedString")
    assertThat(TypeKeyIdentity(TypeIdentity.Class("Session"), forUser).derivedAccessorName())
      .isEqualTo("forUserSession")
  }

  @Test
  fun `extension names resolve by FQ name, nested name, or simple name`() {
    val resolver =
      GraphDependenciesResolver(
        namedExtensions("a/AppGraph.ChildGraph", "b/Other.ChildGraph", "a/Feature"),
      )

    val nested = GraphExtensionType("a/AppGraph.ChildGraph")
    val other = GraphExtensionType("b/Other.ChildGraph")
    assertThat(resolver.matchingExtensions("a.AppGraph.ChildGraph")).containsExactly(nested)
    assertThat(resolver.matchingExtensions("Other.ChildGraph")).containsExactly(other)
    assertThat(resolver.matchingExtensions("Feature"))
      .containsExactly(GraphExtensionType("a/Feature"))
    assertThat(resolver.matchingExtensions("ChildGraph")).containsExactly(nested, other).inOrder()
    assertThat(resolver.matchingExtensions("Graph")).isEmpty()
  }

  @Test
  fun `nested extensions get their enclosing names in the interface name`() {
    val resolver = GraphDependenciesResolver(namedExtensions("a/AppGraph.ChildGraph"))

    val spec = resolver.resolve(resolver.extensionTypes.single())

    assertThat(spec.interfaceName).isEqualTo("AppGraphChildGraphDependencies")
  }

  @Test
  fun `a missing parent report fails before resolving any extension`() {
    val child = extensionGraph("Child", rootGraph("Parent"))

    val failure =
      assertFailsWith<IllegalArgumentException> {
        GraphDependenciesResolver(listOf(child))
      }
    assertThat(failure).hasMessageThat().contains("Missing parent graph report for Parent")
  }

  @Test
  fun `reports missing the extension class ID need a fresh compilation`() {
    val root = rootGraph("Root")
    val child = extensionGraph("Child", root).copy(extensionClassId = null)

    val failure =
      assertFailsWith<IllegalArgumentException> {
        GraphDependenciesResolver(listOf(root, child))
      }
    assertThat(failure).hasMessageThat().contains("--rerun")
  }

  @Test
  fun `resolving an unknown extension fails`() {
    val resolver = GraphDependenciesResolver(listOf(rootGraph("Root")))

    assertFailsWith<IllegalArgumentException> { resolver.resolve(GraphExtensionType("Missing")) }
  }

  private fun resolve(graphs: List<GraphMetadata>, target: String): GraphDependenciesSpec {
    val resolver = GraphDependenciesResolver(graphs)
    return resolver.resolve(resolver.matchingExtensions(target).single())
  }

  private fun namedExtensions(vararg classIds: String): List<GraphMetadata> {
    return classIds.flatMapIndexed { index, id ->
      val parent = rootGraph("Root$index")
      listOf(parent, extensionGraph(id, parent))
    }
  }

  private fun stringValue(value: String) = Constant(ConstantKind.String, value)

  private fun tagsKey(group: AnnotationValueIdentity, vararg values: String): TypeKeyIdentity {
    val tags = AnnotationValueIdentity.Array(values.map(::stringValue))
    return TypeKeyIdentity(
      TypeIdentity.Class("kotlin/Int"),
      AnnotationIdentity("Tags", listOf(group, tags)),
    )
  }

  private fun element(id: String): TypeKeyIdentity {
    val qualifier =
      AnnotationIdentity(
        "dev/zacsweers/metro/internal/MultibindingElement",
        listOf(stringValue("kotlin/String"), stringValue(id)),
      )
    return TypeKeyIdentity(TypeIdentity.Class("kotlin/String"), qualifier)
  }

  private fun inexpressibleNote(key: String, part: String): String =
    "`$key` uses $part, which a generated interface can't declare. Expose it from the parent " +
      "with a concrete type and add an accessor for it."

  /** Renders the fields most tests check on one line. */
  private fun DependencyAccessorSpec.summary(): String {
    return buildString {
      append(key.encoded)
      append(' ')
      append(name)
      if (!isProperty) {
        append("()")
      }
      append(" owners=")
      append(ownerGraphs)
      if (scope != null) {
        append(" scope=")
        append(scope)
      }
      if (isForDescendant) {
        append(" descendant")
      }
      if (overridesParentAccessor) {
        append(" overrides")
      }
    }
  }

  private companion object {
    const val BAR_NOTE =
      "This provider depends on `Bar`, which `Child` provides itself. `Root` must provide it too, " +
        "or move this provider into the standalone graph."
  }
}
