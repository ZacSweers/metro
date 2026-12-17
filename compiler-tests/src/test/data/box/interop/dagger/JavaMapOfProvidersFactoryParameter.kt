// ENABLE_DAGGER_KSP

// FILE: ThingsHolder.java
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Provider;

public class ThingsHolder {
  private final Map<String, Provider<String>> things;

  @Inject ThingsHolder(Map<String, Provider<String>> things) {
    this.things = things;
  }

  public String thing() {
    return things.get("thing").get();
  }
}

// FILE: main.kt
@DependencyGraph
interface AppGraph {
  val holder: ThingsHolder

  @Provides @IntoMap @StringKey("thing") fun provideThing(): String = "OK"
}

fun box(): String = createGraph<AppGraph>().holder.thing()
