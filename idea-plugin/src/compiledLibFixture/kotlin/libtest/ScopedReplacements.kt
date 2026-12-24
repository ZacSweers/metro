// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package libtest

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides

/** Keep the repeated contributions separate from other fixture graphs. */
abstract class ScopedApp

abstract class ScopedUser

abstract class GeneratedApp

abstract class GeneratedUser

@BindingContainer
@ContributesTo(ScopedApp::class)
@ContributesTo(ScopedUser::class)
@ContributesTo(GeneratedApp::class)
@ContributesTo(GeneratedUser::class)
object OriginalBindings {
  @Provides fun originalValue(): String = "original"
}

@BindingContainer
@ContributesTo(ScopedApp::class)
@ContributesTo(ScopedUser::class, replaces = [OriginalBindings::class])
object ReplacementBindings {
  @Provides fun count(): Int = 2
}

interface ScopedService

/** Metro generates a provider container for each contribution scope. */
@Inject
@ContributesBinding(GeneratedApp::class)
@ContributesBinding(GeneratedUser::class, replaces = [OriginalBindings::class])
class ScopedServiceImpl : ScopedService

abstract class CompanionApp

abstract class CompanionUser

/** The companion provides one binding through both container hints. */
@BindingContainer
@ContributesTo(CompanionApp::class)
@ContributesTo(CompanionUser::class)
interface CompanionBindings {
  companion object {
    @Provides fun count(): Int = 2
  }
}
