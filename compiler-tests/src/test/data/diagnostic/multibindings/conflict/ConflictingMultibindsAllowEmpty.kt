// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

@BindingContainer
interface AllowsEmpty {
  @Multibinds(allowEmpty = true) fun allowingEmpty(): Set<String>
}

@BindingContainer
interface RequiresEntries {
  @Multibinds fun requiringEntries(): Set<String>
}

@DependencyGraph(bindingContainers = [AllowsEmpty::class, RequiresEntries::class])
interface <!MULTIBINDING_CONFLICT!>AppGraph<!> {
  val strings: Set<String>
}

@DependencyGraph(bindingContainers = [RequiresEntries::class, AllowsEmpty::class])
interface <!MULTIBINDING_CONFLICT!>ReversedGraph<!> {
  val strings: Set<String>
}
