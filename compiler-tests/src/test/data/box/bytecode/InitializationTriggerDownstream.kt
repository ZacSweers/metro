// METRO_JVM_ONLY
// DEFER_JVM_ALLOCATION
// MODULE: lib
// FILE: Base.kt

@Inject open class Base(val value: String)

// MODULE: main(lib)
// FILE: Named.java

public interface Named {
  default void $metro() {}
}

// FILE: Child.java

public final class Child extends Base implements Named {
  Child() {
    super("ok");
  }

  // A static trigger on Base would change resolution of this invokevirtual.
  public static void call() {
    new Child().$metro();
  }
}

// FILE: Test.kt

fun box(): String {
  Child.call()
  return "OK"
}
