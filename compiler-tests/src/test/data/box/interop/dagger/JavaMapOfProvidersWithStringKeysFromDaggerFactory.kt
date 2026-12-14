// A Dagger-generated factory requests a Java `Map<String, Provider<IThing>>`. Metro should satisfy
// it with the map multibinding declared by a Java `@Multibinds` and contributed from Kotlin with a
// string key. Unlike JavaMapOfProvidersWithClassKeysFromDaggerFactory, this doesn't involve
// KClass/Class interop.

// MODULE: lib
// ENABLE_DAGGER_KSP

// FILE: IThing.java
public interface IThing {}

// FILE: IThingsModule.java
import dagger.Module;
import dagger.multibindings.Multibinds;
import java.util.Map;

@Module
public abstract class IThingsModule {
  @Multibinds
  abstract Map<String, IThing> things();
}

// FILE: Dispatcher.java
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Provider;

public final class Dispatcher {
  public final Map<String, Provider<IThing>> things;

  @Inject
  Dispatcher(Map<String, Provider<IThing>> things) {
    this.things = things;
  }
}

// MODULE: main(lib)
// ENABLE_DAGGER_INTEROP

// FILE: main.kt
import dagger.Binds
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey
import javax.inject.Inject

class Thing @Inject constructor() : IThing

@dagger.Module
interface ThingModule {
  @Binds @IntoMap @StringKey("thing") fun bind(thing: Thing): IThing
}

@DependencyGraph(bindingContainers = [IThingsModule::class, ThingModule::class])
interface AppGraph {
  val dispatcher: Dispatcher
}

fun box(): String {
  val things = createGraph<AppGraph>().dispatcher.things
  assertEquals(setOf("thing"), things.keys)
  assertIs<Thing>(things.getValue("thing").get())
  return "OK"
}
