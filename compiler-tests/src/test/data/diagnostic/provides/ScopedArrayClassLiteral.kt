// RUN_PIPELINE_TILL: BACKEND
// METRO_JVM_ONLY

import kotlin.reflect.KClass

@BindingContainer
object Bindings {
  @Provides @SingleIn(AppScope::class)
  fun strings(): KClass<*> = Array<String>::class
}
