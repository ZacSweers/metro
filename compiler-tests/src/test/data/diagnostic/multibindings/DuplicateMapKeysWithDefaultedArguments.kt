// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

// A report shows a map key, qualifier and scope the way the use site wrote them. An argument left
// at its default is left out. An argument after a defaulted one keeps its parameter name.

@MapKey(unwrapValue = false)
annotation class RouteKey(val group: String = "default", val id: Int = 0)

@Qualifier annotation class Tagged(val tag: String = "untagged")

@Scope annotation class Cached(val name: String = "default")

@Cached
@DependencyGraph
interface AppGraph {
  val <!DUPLICATE_MAP_KEY!>namedRoutes<!>: Map<RouteKey, String>
  val <!DUPLICATE_MAP_KEY!>positionalRoutes<!>: Map<RouteKey, Long>

  @Provides @Tagged fun provideSeed(): Int = 1

  // The first argument is defaulted, so the second one is named.
  @Provides @IntoMap @RouteKey(id = 1) fun provideFirstNamed(@Tagged seed: Int): String = "first"

  @Cached @Provides @IntoMap @RouteKey(id = 1) fun provideSecondNamed(): String = "second"

  // Only the last argument is defaulted, so the first one stays positional.
  @Provides @IntoMap @RouteKey("admin") fun provideFirstPositional(): Long = 1L

  @Provides @IntoMap @RouteKey("admin") fun provideSecondPositional(): Long = 2L
}
