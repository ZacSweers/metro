// MIN_COMPILER_VERSION: 2.4.20-dev-6138
// GENERATE_CLASSES_IN_IR: true

interface Api

@AssistedInject
class Product

@AssistedFactory
@ContributesTo(AppScope::class)
@ContributesBinding(AppScope::class, binding<@Named("factory") Api>())
interface Factory : Api {
  fun create(): Product
}

@DependencyGraph(AppScope::class)
interface AppGraph {
  @Named("factory") val factory: Api
  @Provides fun product(): Product = Product()
}

fun box(): String {
  assertTrue(createGraph<AppGraph>().factory is Factory)
  return "OK"
}
