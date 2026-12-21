// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT

abstract class SessionScope
abstract class PreviewScope

interface EquipmentRepository

@ContributesBinding(SessionScope::class)
@Inject
class CachedEquipmentRepository : EquipmentRepository

@ContributesBinding(PreviewScope::class)
@Inject
class PreviewEquipmentRepository : EquipmentRepository

@Inject
@SingleIn(AppScope::class)
class SpikeActions(<!MISSING_BINDING!>val repository: EquipmentRepository<!>)

@DependencyGraph(AppScope::class)
interface AppGraph {
  val actions: SpikeActions

  fun createSession(): SessionGraph
  fun createPreview(): PreviewGraph
}

@GraphExtension(SessionScope::class)
interface SessionGraph

@GraphExtension(PreviewScope::class)
interface PreviewGraph
