// ENABLE_DAGGER_INTEROP
// ENABLE_KCLASS_TO_CLASS_INTEROP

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

// FILE: ThingsHolder.java
import java.util.Map;
import javax.inject.Provider;

public interface ThingsHolder {
  Map<Class<?>, Provider<IThing>> things();
}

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
interface AppGraph : ThingsHolder

fun box(): String {
  val things = createGraph<AppGraph>().things()
  assertEquals(setOf<Class<*>>(Thing::class.java), things.keys)
  assertIs<Thing>(things.getValue(Thing::class.java).get())
  return "OK"
}
