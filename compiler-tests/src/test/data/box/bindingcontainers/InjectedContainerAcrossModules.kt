// MODULE: lib
class Label(val value: String)

@Inject
@BindingContainer
class LabelBindings(private val value: String) {
  @Provides fun label(): Label = Label(value)
}

// MODULE: main(lib)
@DependencyGraph
interface Producer {
  val bindings: LabelBindings

  @Provides fun value(): String = "OK"
}

@DependencyGraph
interface Consumer {
  val label: Label

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Includes bindings: LabelBindings): Consumer
  }
}

fun box(): String {
  val bindings = createGraph<Producer>().bindings
  return createGraphFactory<Consumer.Factory>().create(bindings).label.value
}
