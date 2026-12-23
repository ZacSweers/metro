// RUN_PIPELINE_TILL: FIR2IR
// RENDER_IR_DIAGNOSTICS_FULL_TEXT
// OPTIONAL_DEPENDENCY_BEHAVIOR: DEFAULT

interface Missing

@Inject
class Indirect(val missing: Missing)

@Inject
class Direct(
  optional: Missing = error("unused"),
  <!MISSING_BINDING!>val required: Missing<!>,
  val deferred: Lazy<Missing>,
  val indirect: Indirect,
)

// The default on Root can't shorten the path to a required request.
@Inject
class Root(val direct: Direct, optional: Missing = error("unused"))

@DependencyGraph
interface AppGraph {
  val root: Root
}
