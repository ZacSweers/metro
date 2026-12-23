// METRO_JVM_ONLY

import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType

@Inject class Input(val text: String)
class Token(val first: Input, val second: Input)

@DependencyGraph
interface Parent<T> {
  val child: Child

  @Provides fun text(): String = "parent"
  @Provides private fun token(first: Input, second: Input): Token = Token(first, second)
}

@GraphExtension
interface Child {
  val token: Provider<Token>
}

fun box(): String {
  val parent = createGraph<Parent<String>>()
  val child = parent.child
  val provider = child.token

  val parentField = child.javaClass.declaredFields.single { it.type == parent.javaClass }
  val parentType = parentField.genericType as ParameterizedType
  assertEquals(child.javaClass.typeParameters.single(), parentType.actualTypeArguments.single())

  // Follow the captured input providers too. A switching provider can retain the child there.
  fun checkCaptures(value: Provider<*>) {
    for (field in value.javaClass.declaredFields) {
      if (!Modifier.isStatic(field.modifiers)) {
        field.isAccessible = true
        val captured = field.get(value)
        assertNotSame(child, captured)
        if (captured is Provider<*>) {
          checkCaptures(captured)
        }
      }
    }
  }
  checkCaptures(provider)
  val first = provider()
  assertNotSame(first.first, first.second)
  assertNotSame(first.first, provider().first)
  return "OK"
}
