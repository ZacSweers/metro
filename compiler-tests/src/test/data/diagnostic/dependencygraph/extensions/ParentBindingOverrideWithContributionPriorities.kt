// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// PARENT_BINDING_OVERRIDE_SEVERITY: ERROR

interface Service

@ContributesBinding(AppScope::class) @Inject class FallbackService : Service

@ContributesBinding(AppScope::class, priority = 1) @Inject class PreferredService : Service

@DependencyGraph(AppScope::class)
interface ParentGraph {
  val service: Service
  val childGraph: ChildGraph
}

@GraphExtension
interface ChildGraph {
  @Provides fun <!PARENT_BINDING_OVERRIDE_ERROR!>provideService<!>(): Service = object : Service {}
}
