// A Dagger-generated factory requests a Java `Map<Class<?>, Provider<IThing>>`. Metro should
// satisfy it with the map multibinding declared by a Java `@Multibinds` and contributed from Kotlin
// with a class key. See JavaMapOfProvidersWithStringKeysFromDaggerFactory for the same setup
// without class keys.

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
  abstract Map<Class<?>, IThing> things();
}

// FILE: Dispatcher.java
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Provider;

public final class Dispatcher {
  public final Map<Class<?>, Provider<IThing>> things;

  @Inject
  Dispatcher(Map<Class<?>, Provider<IThing>> things) {
    this.things = things;
  }
}

// MODULE: main(lib)
// ENABLE_DAGGER_INTEROP
// ENABLE_KCLASS_TO_CLASS_INTEROP

// FILE: main.kt
import dagger.Binds
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap
import javax.inject.Inject

class Thing @Inject constructor() : IThing

@dagger.Module
interface ThingModule {
  @Binds @IntoMap @ClassKey(Thing::class) fun bind(thing: Thing): IThing
}

@DependencyGraph(bindingContainers = [IThingsModule::class, ThingModule::class])
interface AppGraph {
  val dispatcher: Dispatcher
}

fun box(): String {
  val things = createGraph<AppGraph>().dispatcher.things
  assertEquals(setOf<Class<*>>(Thing::class.java), things.keys)
  assertIs<Thing>(things.getValue(Thing::class.java).get())
  return "OK"
}
