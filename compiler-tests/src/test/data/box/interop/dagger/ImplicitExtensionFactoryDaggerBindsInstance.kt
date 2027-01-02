// ENABLE_DAGGER_INTEROP
import dagger.BindsInstance
import dagger.Component
import dagger.Module
import dagger.Provides
import dagger.Subcomponent

@Module
class ChildModule {
  @Provides fun provideMessage(name: String, count: Int): Long = (name.length + count).toLong()
}

@Subcomponent(modules = [ChildModule::class])
interface ChildComponent {
  val name: String
  val message: Long
}

@Module
class AppModule {
  @Provides fun provideCount(): Int = 3
}

@Component(modules = [AppModule::class])
interface AppComponent {
  fun createChild(@BindsInstance name: String): ChildComponent
}

fun box(): String {
  val child = createGraph<AppComponent>().createChild("four")
  assertEquals("four", child.name)
  assertEquals(7L, child.message)
  return "OK"
}
