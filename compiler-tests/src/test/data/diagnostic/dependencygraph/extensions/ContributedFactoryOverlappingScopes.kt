// RENDER_DIAGNOSTICS_FULL_TEXT

package test

abstract class UserScope
abstract class SessionScope

@GraphExtension(UserScope::class, additionalScopes = [SessionScope::class])
interface UserGraph {
  <!GRAPH_CREATORS_ERROR!>@GraphExtension.Factory<!>
  @ContributesTo(UserScope::class)
  @ContributesTo(SessionScope::class)
  interface Factory {
    fun create(): UserGraph
  }
}
