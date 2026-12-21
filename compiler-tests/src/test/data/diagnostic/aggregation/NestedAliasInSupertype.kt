// LANGUAGE: +NestedTypeAliases
// GENERATE_CONTRIBUTION_HINTS_IN_FIR

open class Base

class Feature : <!CYCLIC_INHERITANCE_HIERARCHY!>Feature.Alias<!>() {
  typealias Alias = <!RECURSIVE_TYPEALIAS_EXPANSION!>Base<!>

  @ContributesTo(AppScope::class)
  interface Bindings
}
