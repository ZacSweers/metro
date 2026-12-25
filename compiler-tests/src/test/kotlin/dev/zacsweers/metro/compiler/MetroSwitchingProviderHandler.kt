// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler

import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.test.backend.handlers.AbstractIrHandler
import org.jetbrains.kotlin.test.backend.ir.IrBackendInput
import org.jetbrains.kotlin.test.directives.model.RegisteredDirectives
import org.jetbrains.kotlin.test.model.TestModule
import org.jetbrains.kotlin.test.services.TestServices

/** A fixture can still pass its box assertions after it drops below the indexed cache threshold. */
internal class MetroSwitchingProviderHandler(testServices: TestServices) :
  AbstractIrHandler(testServices) {
  private var fixtureDirectives: RegisteredDirectives? = null
  private var hasCache = false
  private var hasExpectedRead = false

  override fun processModule(module: TestModule, info: IrBackendInput) {
    if (MetroDirectives.TEST_SWITCHING_PROVIDER_MODES !in module.directives) {
      return
    }

    fixtureDirectives = module.directives
    val providersOnly = MetroDirectives.EXPECT_INDEXED_PROVIDER_SLOTS in module.directives
    val accessor =
      if (providersOnly) {
        "provider"
      } else {
        "get"
      }

    info.irModuleFragment.acceptChildrenVoid(
      object : IrVisitorVoid() {
        override fun visitElement(element: IrElement) {
          if (element is IrConstructorCall && element.type.classFqName in cacheTypes) {
            hasCache = true
          } else if (
            element is IrCall && element.dispatchReceiver?.type?.classFqName in cacheTypes
          ) {
            if (element.symbol.owner.name.asString() == accessor) {
              hasExpectedRead = true
            }
          }

          if (!hasCache || !hasExpectedRead) {
            element.acceptChildrenVoid(this)
          }
        }
      },
    )
  }

  override fun processAfterAllModules(someAssertionWasFailed: Boolean) {
    // A module that only declares bindings won't construct the graph's cache.
    val directives = fixtureDirectives ?: return
    if (someAssertionWasFailed) {
      return
    }

    val mode = MetroDirectives.switchingProviderTestMode(directives)
    val providersOnly = MetroDirectives.EXPECT_INDEXED_PROVIDER_SLOTS in directives
    val expectCache =
      when (mode) {
        IndexedBindingCacheMode.NONE -> false
        IndexedBindingCacheMode.VALUE_ONLY -> !providersOnly
        IndexedBindingCacheMode.ALL -> true
      }

    assertions.assertEquals(expectCache, hasCache) {
      if (expectCache) {
        "No indexed binding cache in $mode. " +
          "Check that enough eligible bindings of the same kind share a switch to meet the threshold."
      } else {
        "Unexpected indexed binding cache in $mode."
      }
    }

    if (expectCache) {
      assertions.assertTrue(hasExpectedRead) {
        val kind =
          if (providersOnly) {
            "provider"
          } else {
            "value"
          }
        "Expected a read from an indexed $kind slot in $mode."
      }
    }
  }

  private companion object {
    val cacheTypes =
      setOf(
        MetroClassIds.indexedBindingCache.asSingleFqName(),
        MetroClassIds.suspendIndexedBindingCache.asSingleFqName(),
      )
  }
}
