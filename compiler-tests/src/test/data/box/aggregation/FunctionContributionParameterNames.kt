// ENABLE_TOP_LEVEL_FUNCTION_INJECTION
// CONTRIBUTES_AS_INJECT
// LANGUAGE: +ContextParameters
// GENERATE_CONTRIBUTION_PROVIDERS: true
// GENERATE_CONTRIBUTION_HINTS_IN_FIR
// METRO_JVM_ONLY
// WITH_REFLECT

// Both unnamed lists need unique provider names alongside an explicit parameter.

import kotlin.reflect.full.declaredFunctions
import kotlin.reflect.full.valueParameters

context(_: List<String>, _: List<Int>)
@ContributesIntoSet(AppScope::class)
fun greeting(`$context_List`: String): String = `$context_List`

fun box(): String {
  val container = Class.forName("GreetingContributions\$ToAppScope").kotlin
  val provider = container.declaredFunctions.single()
  val names = provider.valueParameters.map { requireNotNull(it.name) }
  assertEquals("\$context_List", names.last())
  assertEquals(3, names.distinct().size, names.toString())
  return "OK"
}
