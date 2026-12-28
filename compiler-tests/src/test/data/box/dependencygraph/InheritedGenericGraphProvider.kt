class Result<T>(val value: T)

interface Providers<T> {
  @Provides fun result(value: T): Result<T> = Result(value)
}

@DependencyGraph
interface AppGraph : Providers<String> {
  @Provides fun value(): String = "OK"

  val result: Result<String>
}

/** The implemented receiver specializes the provider key and its dependency together. */
fun box(): String {
  return createGraph<AppGraph>().result.value
}
