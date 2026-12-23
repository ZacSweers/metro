// RUN_PIPELINE_TILL: BACKEND

import kotlin.reflect.KClass

@BindingContainer
object Bindings {
  @Provides <!INLINABLE_PROVIDES_WARNING!>@SingleIn(AppScope::class)<!>
  fun ints(): KClass<*> = IntArray::class
}
