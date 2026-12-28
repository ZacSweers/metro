// METRO_JVM_ONLY
// MODULE: lib
// FILE: Library.kt

class Foo(val text: String)

@BindingContainer
object Sources {
  @Provides @SingleIn(AppScope::class)
  fun items(): Map<String, Provider<Foo>> = mapOf("x" to providerOf(Foo("OK")))

  @Provides fun labels(): Map<String, @JvmWildcard String> = mapOf("x" to "OK")

  @Provides fun counts(): Map<String, @JvmSuppressWildcards Number> = mapOf("x" to 1)

  @Provides
  val flags: Map<String, @JvmSuppressWildcards Provider<Boolean>>
    get() = mapOf("x" to providerOf(true))
}

// MODULE: main(lib)
// FILE: JavaReader.java
import dev.zacsweers.metro.Provider;
import java.util.Map;

public final class JavaReader {
  // Existing callers use these wildcard signatures for maps of plain values.
  public static String readLabel() {
    Provider<Map<String, ? extends Number>> counts = Sources.CountsMetroFactory.create();
    Map<String, String> labels = Sources.LabelsMetroFactory.create().invoke();
    return labels.get("x") + counts.invoke().get("x");
  }

  public static boolean readFlag() {
    Provider<Map<String, Provider<Boolean>>> flags = Sources.FlagsMetroFactory.create();
    return flags.invoke().get("x").invoke();
  }

  public static Foo read() {
    Provider<Map<String, ? extends Provider<Foo>>> source = Sources.ItemsMetroFactory.create();
    return source.invoke().get("x").invoke();
  }
}

// FILE: Caller.kt

/** Java uses the factory supertype. Kotlin calls the concrete invoke method. */
@Suppress("DEPRECATION_ERROR")
fun box(): String {
  assertEquals("OK1", JavaReader.readLabel())
  assertTrue(JavaReader.readFlag())
  assertEquals("OK", JavaReader.read().text)
  val factory = Sources.ItemsMetroFactory.create()
  val entry: Provider<Foo> = factory.invoke().getValue("x")
  return entry().text
}
