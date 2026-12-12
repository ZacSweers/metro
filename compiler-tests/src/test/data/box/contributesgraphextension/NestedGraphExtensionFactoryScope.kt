// FILE: Imported.kt
package imported

abstract class App

@ContributesTo(App::class)
interface ImportedValues {
  val number: Int
}

// FILE: Graphs.kt
package test

import imported.App

@DependencyGraph(App::class)
interface ImportedGraph {
  @Provides fun number(): Int = 42
}

class Scenarios {
  object Simple {
    abstract class App
    abstract class LoggedIn

    @GraphExtension(LoggedIn::class)
    interface LoggedInGraph {
      val text: String

      @ContributesTo(App::class)
      @GraphExtension.Factory
      interface Factory {
        fun create(): LoggedInGraph
      }
    }

    @DependencyGraph(App::class)
    interface Graph {
      @Provides fun text(): String = "OK"
    }
  }
}

fun box(): String {
  assertEquals(42, createGraph<ImportedGraph>().number)
  val graph = createGraph<Scenarios.Simple.Graph>()
  val factory = graph.asContribution<Scenarios.Simple.LoggedInGraph.Factory>()
  return factory.create().text
}
