// ENABLE_DAGGER_INTEROP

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

// FILE: ThingsHolder.java
import java.util.Map;
import javax.inject.Provider;

public interface ThingsHolder {
  Map<String, Provider<IThing>> things();
}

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
interface AppGraph : ThingsHolder

fun box(): String {
  val things = createGraph<AppGraph>().things()
  assertEquals(setOf("thing"), things.keys)
  assertIs<Thing>(things.getValue("thing").get())
  return "OK"
}
