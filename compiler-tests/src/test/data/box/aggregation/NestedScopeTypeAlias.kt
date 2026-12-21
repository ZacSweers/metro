// LANGUAGE: +NestedTypeAliases

class Feature {
  class FeatureScope
  typealias LocalScope = FeatureScope
}

@ContributesTo(Feature.LocalScope::class)
interface FeatureBindings {
  @Provides fun message(): String = "OK"
}

@DependencyGraph(Feature.FeatureScope::class)
interface Graph {
  val message: String
}

fun box(): String = createGraph<Graph>().message
