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
  private val reads = mutableSetOf<String>()

  override fun processModule(module: TestModule, info: IrBackendInput) {
    if (MetroDirectives.TEST_SWITCHING_PROVIDER_MODES !in module.directives) {
      return
    }

    fixtureDirectives = module.directives

    info.irModuleFragment.acceptChildrenVoid(
      object : IrVisitorVoid() {
        override fun visitElement(element: IrElement) {
          if (element is IrConstructorCall && element.type.classFqName in cacheTypes) {
            hasCache = true
          } else if (
            element is IrCall && element.dispatchReceiver?.type?.classFqName in cacheTypes
          ) {
            val accessor = element.symbol.owner.name.asString()
            if (accessor == "get" || accessor == "provider") {
              reads += accessor
            }
          }

          element.acceptChildrenVoid(this)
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
    val mixed = MetroDirectives.EXPECT_MIXED_INDEXED_SLOTS in directives
    require(!providersOnly || !mixed) {
      "Choose either EXPECT_INDEXED_PROVIDER_SLOTS or EXPECT_MIXED_INDEXED_SLOTS."
    }

    val expectedReads = buildSet {
      if (!providersOnly && mode != IndexedBindingCacheMode.NONE) {
        add("get")
      }

      val hasProviderSlots = providersOnly || mixed
      if (hasProviderSlots && mode == IndexedBindingCacheMode.ALL) {
        add("provider")
      }
    }

    val expectCache = expectedReads.isNotEmpty()
    assertions.assertEquals(expectCache, hasCache) {
      if (expectCache) {
        "No indexed binding cache in $mode. " +
          "Check that enough eligible bindings of the same kind share a switch to meet the threshold."
      } else {
        "Unexpected indexed binding cache in $mode."
      }
    }

    assertions.assertEquals(expectedReads, reads) {
      "Expected cache reads $expectedReads in $mode, found $reads."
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
