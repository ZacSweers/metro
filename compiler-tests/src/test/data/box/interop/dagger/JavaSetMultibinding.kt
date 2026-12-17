// ENABLE_DAGGER_KSP

// FILE: Things.java
import java.util.Set;

public interface Things {
  Set<String> things();
}

// FILE: ThingsHolder.java
import java.util.Set;
import javax.inject.Inject;

public class ThingsHolder {
  public final Set<String> things;

  @Inject ThingsHolder(Set<String> things) {
    this.things = things;
  }
}

// FILE: main.kt
@DependencyGraph
interface AppGraph : Things {
  val holder: ThingsHolder

  @Provides @IntoSet fun provideThing(): String = "OK"
}

fun box(): String {
  val graph = createGraph<AppGraph>()
  assertEquals(setOf("OK"), graph.things())
  return graph.holder.things.single()
}
