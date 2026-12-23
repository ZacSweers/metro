// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package libtest_names

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.binding

abstract class Scope

interface Reader

interface Writer

// Both scopes use the same hint name. Each graph should see only its own provider.
@Inject
@ContributesBinding(libtest.names.Scope::class, binding = binding<Reader>())
@ContributesBinding(Scope::class, binding = binding<Writer>())
internal class SharedProvider : Reader, Writer

interface Marker

// A public source is visible even when no provider matches the requested scope.
@ContributesBinding(libtest.names.Scope::class)
@ContributesBinding(Scope::class)
object SharedMarker : Marker

interface DirectMarker

// This source contributes its own container to a third scope with the same hint name.
@BindingContainer
@ContributesTo(libtest.names_Scope::class)
@ContributesBinding(libtest.names.Scope::class)
@ContributesBinding(Scope::class)
object MixedContainer : DirectMarker {
  @Provides fun label(): String = "mixed"
}
