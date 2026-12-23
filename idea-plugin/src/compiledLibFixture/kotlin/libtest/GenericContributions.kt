// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package libtest

import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.SingleIn

abstract class GenericApp

abstract class GenericUser

/** Only the two unqualified numeric contributions compete by priority. */
interface Formatter<T>

@Inject @ContributesBinding(GenericApp::class) class FallbackFormatter<T : Number> : Formatter<T>

@Inject
@ContributesBinding(GenericApp::class, priority = 1)
class PreferredFormatter<N : Number> : Formatter<N>

@Inject
@ContributesBinding(GenericApp::class, priority = 2)
class TextFormatter<S : CharSequence> : Formatter<S>

@Inject
@Named("other")
@ContributesBinding(GenericApp::class)
class OtherFormatter<T : Number> : Formatter<T>

interface GenericCache<T>

/** Each scope generates a separate provider for the same implementation. */
@Inject
@SingleIn(GenericApp::class)
@ContributesBinding(GenericApp::class)
@ContributesBinding(GenericUser::class, priority = 1)
internal class GenericStore<T : Any>(val value: T) : GenericCache<T>
