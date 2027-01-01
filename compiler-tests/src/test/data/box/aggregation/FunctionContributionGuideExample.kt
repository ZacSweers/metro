// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CLASSES_IN_IR: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// MIN_COMPILER_VERSION: 2.4.20-dev-6138

// The guide uses the return type for the set and an explicit supertype for the map.

interface Cache
@Inject class FileSystem
class DiskCache(val fileSystem: FileSystem) : Cache

@ContributesIntoSet(AppScope::class)
@ContributesIntoMap(AppScope::class, binding = binding<Cache>())
@StringKey("disk")
internal fun provideDiskCache(fileSystem: FileSystem): DiskCache = DiskCache(fileSystem)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val diskCaches: Set<DiskCache>
  val caches: Map<String, Cache>
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals(1, graph.diskCaches.size)
  assertIs<DiskCache>(graph.caches.getValue("disk"))
  return "OK"
}
