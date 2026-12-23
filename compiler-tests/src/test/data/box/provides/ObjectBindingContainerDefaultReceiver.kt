class Receipt(val owner: Entries)
class Deferred(val get: () -> Receipt)
class Client(val receipt: Receipt, val deferred: Deferred)

@BindingContainer
object Entries {
  @Provides
  fun client(
    receipt: Receipt = Receipt(this),
    deferred: Deferred = Deferred { Receipt(this@Entries) },
  ): Client = Client(receipt, deferred)
}

@DependencyGraph(bindingContainers = [Entries::class])
interface Graph {
  val client: Client
  val clients: Provider<Client>
}

fun box(): String {
  val graph = createGraph<Graph>()
  for (client in listOf(graph.client, graph.clients())) {
    assertSame(Entries, client.receipt.owner)
    assertSame(Entries, client.deferred.get().owner)
  }
  return "OK"
}
