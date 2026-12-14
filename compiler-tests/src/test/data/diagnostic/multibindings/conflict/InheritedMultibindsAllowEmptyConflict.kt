// RUN_PIPELINE_TILL: FIR2IR

@DependencyGraph
interface <!MULTIBINDING_CONFLICT!>AppGraph<!> {
  @Multibinds(allowEmpty = true) val names: Map<String, String>
  fun child(): ChildGraph
}

@GraphExtension
interface ChildGraph {
  @Multibinds(allowEmpty = false) fun requiredNames(): Map<String, String>

  @Provides @IntoMap @StringKey("key") fun name(): String = "value"
}
