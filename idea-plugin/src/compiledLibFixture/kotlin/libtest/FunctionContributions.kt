// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package libtest

import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

// The IDE uses the generated NotesSender class to find a compiled function's set entry.
abstract class FunctionScope

class Sender<T>(val value: T)

@Inject @ContributesIntoSet(FunctionScope::class) fun notesSender(): Sender<*> = Sender("notes")
