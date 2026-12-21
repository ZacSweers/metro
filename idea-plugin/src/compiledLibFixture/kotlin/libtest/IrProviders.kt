// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package libtest

import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding

abstract class IrProviderScope

interface Reader

interface Writer

@Inject
@ContributesBinding(IrProviderScope::class, binding = binding<Writer>(), priority = 10)
@ContributesBinding(IrProviderScope::class, binding = binding<Reader>())
internal class SharedStore : Reader, Writer

interface Listener

@Inject @ContributesIntoSet(IrProviderScope::class) class StoreListener : Listener

@Inject class StoreDependency

interface Repository

@Inject
@ContributesBinding(IrProviderScope::class, priority = 42)
internal class DependentRepository(val dependency: StoreDependency) : Repository

interface ScopedReader

interface ScopedWriter

@Inject
@SingleIn(IrProviderScope::class)
@ContributesBinding(IrProviderScope::class, binding = binding<ScopedReader>())
@ContributesBinding(IrProviderScope::class, binding = binding<ScopedWriter>())
internal class ScopedStore(val dependency: StoreDependency) : ScopedReader, ScopedWriter
