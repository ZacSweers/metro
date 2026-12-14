// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.ir

import dev.zacsweers.metro.compiler.graph.WrappedType
import kotlin.test.assertSame
import org.jetbrains.kotlin.builtins.DefaultBuiltIns
import org.jetbrains.kotlin.descriptors.impl.EmptyPackageFragmentDescriptor
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.declarations.impl.IrFactoryImpl
import org.jetbrains.kotlin.ir.declarations.impl.IrFileImpl
import org.jetbrains.kotlin.ir.declarations.impl.IrModuleFragmentImpl
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.NaiveSourceBasedFileEntryImpl
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.junit.Test

class CanonicalProviderKeyReuseTest {
  @Test
  fun keepsExistingKeyWhenProviderTypeMatches() {
    val moduleDescriptor = DefaultBuiltIns.Instance.builtInsModule
    val module = IrModuleFragmentImpl(moduleDescriptor)
    val file =
      IrFileImpl(
        fileEntry = NaiveSourceBasedFileEntryImpl("Wrapper.kt"),
        packageFragmentDescriptor =
          EmptyPackageFragmentDescriptor(moduleDescriptor, FqName("test")),
        module = module,
      )
    val provider =
      IrFactoryImpl.buildClass { name = Name.identifier("Wrapper") }
        .apply {
          parent = file
        }
    val value =
      IrFactoryImpl.buildClass { name = Name.identifier("Value") }
        .apply {
          parent = file
        }
        .typeWith()
    val key =
      IrContextualTypeKey(
        IrTypeKey(value),
        WrappedType.Provider(WrappedType.Canonical(value), provider.classIdOrFail),
      )

    assertSame(key, key.wrapInProvider(provider))
  }
}
