@BindingContainer
class Entries {
  private val values = mutableListOf<String>()

  @Provides @ElementsIntoSet fun batch(): Collection<String> {
    values += "A"
    return values
  }

  @Provides @IntoSet fun item(): String {
    values += "B"
    return "X"
  }
}

// Request each form separately so the direct getter can't reuse the provider.
@DependencyGraph(bindingContainers = [Entries::class])
interface DirectGraph {
  val strings: Set<String>
}

@DependencyGraph(bindingContainers = [Entries::class])
interface ProviderGraph {
  val strings: Provider<Set<String>>
}

fun box(): String {
  val expected = listOf("X", "A", "B")
  assertEquals(expected, createGraph<DirectGraph>().strings.toList())
  assertEquals(expected, createGraph<ProviderGraph>().strings().toList())
  return "OK"
}
