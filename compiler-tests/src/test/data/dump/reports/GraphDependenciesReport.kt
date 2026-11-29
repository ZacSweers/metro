// RUN_PIPELINE_TILL: BACKEND
// Generated accessors have different source offsets across Kotlin versions.
// NORMALIZE_REPORT_SOURCE_LOCATIONS
// CHECK_REPORTS: graph-metadata/graph-AppGraph.json
// CHECK_REPORTS: graph-metadata/graph-AppGraph-Impl-ChildGraphImpl.json
// CHECK_REPORTS: graph-metadata/graph-AppGraph-Impl-ChildGraphImpl-GrandchildGraphImpl.json

@Qualifier annotation class Tags(val group: String, vararg val values: String)

class Cache

class Clock

class ChildDep

class Greeting(val text: String)

// Only the assisted Presenter requests these two.
class Analytics

class Database

interface Logger

@Inject class RealLogger : Logger

@Inject
class ChildConsumer(
  val cache: Cache,
  val clock: Clock,
  @Named("api") apiUrl: String,
  val greeting: Greeting,
)

@Inject
class GrandchildConsumer(
  val cache: Cache,
  val clock: Clock,
  @Named("api") apiUrl: String,
  @Tags("main", "a", "b") tagged: Int,
  val childDep: ChildDep,
  val greeting: Greeting,
  val logger: Logger,
)

@AssistedInject
class Presenter(@Assisted val id: String, val analytics: Analytics, val database: Database) {
  @AssistedFactory
  interface Factory {
    fun create(id: String): Presenter
  }
}

@GraphExtension
interface GrandchildGraph {
  val consumer: GrandchildConsumer
  val presenterFactory: Presenter.Factory
  val plugins: Set<String>
}

@GraphExtension
interface ChildGraph {
  val consumer: ChildConsumer
  val plugins: Set<String>
  val grandchild: GrandchildGraph

  @Provides fun provideChildDep(): ChildDep = ChildDep()

  @Provides @IntoSet fun childPlugin(): String = "child"

  // Overrides the root graph's Greeting.
  @Provides fun provideChildGreeting(): Greeting = Greeting("child")

  @GraphExtension.Factory
  interface Factory {
    fun create(): ChildGraph
  }
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  val childFactory: ChildGraph.Factory
  val plugins: Set<String>

  @Binds val RealLogger.bindLogger: Logger

  @Provides @SingleIn(AppScope::class) fun provideCache(): Cache = Cache()

  @Provides @SingleIn(AppScope::class) fun provideDatabase(): Database = Database()

  @Provides fun provideAnalytics(): Analytics = Analytics()

  @Provides fun provideClock(): Clock = Clock()

  @Provides @Named("api") fun provideApiUrl(): String = "https://example.com"

  @Provides @Tags("main", "a", "b") fun provideTagged(): Int = 3

  @Provides @IntoSet fun rootPlugin(): String = "root"

  @Provides fun provideGreeting(): Greeting = Greeting("root")
}
