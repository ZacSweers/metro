// RUN_PIPELINE_TILL: FIR2IR
// ENABLE_FULL_BINDING_GRAPH_VALIDATION

@BindingContainer
interface Names {
  @Multibinds fun requiredNames(): Set<String>
  @Multibinds(allowEmpty = true) fun optionalNames(): Set<String>
}

@DependencyGraph(bindingContainers = [Names::class])
interface <!MULTIBINDING_CONFLICT!>AppGraph<!>
