// RUN_PIPELINE_TILL: BACKEND

import kotlin.reflect.KClass

interface Mode

private object HiddenMode : Mode
private enum class HiddenChoice : Mode { First }
enum class Choice : Mode { First }
object DefaultMode : Mode

@BindingContainer
object Bindings {
  @Provides @SingleIn(AppScope::class)
  fun hiddenObject(): Mode = HiddenMode

  @Provides @SingleIn(AppScope::class)
  fun hiddenEnum(): Mode = HiddenChoice.First

  @Provides <!INLINABLE_PROVIDES_WARNING!>@SingleIn(AppScope::class)<!>
  fun publicEnum(): Mode = Choice.First

  @Provides <!INLINABLE_PROVIDES_WARNING!>@SingleIn(AppScope::class)<!>
  fun publicObject(): Mode = DefaultMode

  @Provides <!INLINABLE_PROVIDES_WARNING!>@SingleIn(AppScope::class)<!>
  fun publicClass(): KClass<*> = Choice::class

  @Provides @SingleIn(AppScope::class)
  fun hiddenClass(): KClass<*> = HiddenChoice::class

  val configuredMode: DefaultMode get() = DefaultMode

  @Provides @SingleIn(AppScope::class)
  fun propertyRead(): Mode = configuredMode
}
