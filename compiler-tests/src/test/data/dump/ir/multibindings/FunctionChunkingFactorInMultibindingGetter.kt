// MULTIBINDING_CHUNK_SIZE: 4
// MULTIBINDING_GETTER_THRESHOLD: 4
// FUNCTION_CHUNKING_FACTOR: 0.5

// FILE: Bindings.kt
// EXTERNAL_FILE
@BindingContainer
object Bindings {
  @Provides @IntoSet fun one(): Int = 1
  @Provides @IntoSet fun two(): Int = 2
  @Provides @IntoSet fun three(): Int = 3
}

@Inject class Consumer(val values: Set<Int>)

// FILE: Graph.kt
// Three entries now exceed both limits. The consumer reads a getter that calls two helpers.
@DependencyGraph(bindingContainers = [Bindings::class])
interface AppGraph {
  val consumer: Consumer
}
