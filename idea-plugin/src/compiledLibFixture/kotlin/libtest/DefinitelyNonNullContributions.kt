// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package libtest

import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ExposeImplBinding
import dev.zacsweers.metro.Inject

abstract class AliasWithFallback

abstract class AliasAlone

abstract class ProviderAlone

interface Encoder<T>

// Keep the generated aliases in this library even when contribution providers are enabled.
@Inject
@ExposeImplBinding
@ContributesBinding(AliasWithFallback::class)
class FallbackEncoder<T> : Encoder<T>

@Inject
@ExposeImplBinding
@ContributesBinding(AliasWithFallback::class, priority = 1)
@ContributesBinding(AliasAlone::class)
class NonNullEncoder<T> : Encoder<T & Any>

@Inject @ContributesBinding(ProviderAlone::class) class ProvidedEncoder<T> : Encoder<T & Any>
