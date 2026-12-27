// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.symbols

import dev.zacsweers.metro.compiler.MetroIds.ClassIds
import dev.zacsweers.metro.compiler.MetroIds.FqNames
import dev.zacsweers.metro.compiler.MetroIds.Names
import dev.zacsweers.metro.compiler.MetroIds.StringNames
import dev.zacsweers.metro.compiler.asName
import dev.zacsweers.metro.compiler.compat.CompatContext
import dev.zacsweers.metro.compiler.ir.irLazy
import dev.zacsweers.metro.compiler.ir.requireSimpleFunction
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.util.companionObject
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.nestedClasses
import org.jetbrains.kotlin.ir.util.nonDispatchParameters
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId

internal interface FrameworkSymbols {
  val canonicalProviderType: IrClassSymbol
  val setFactoryBuilder: IrClassSymbol
  val setFactoryBuilderFunction: IrSimpleFunctionSymbol
  val setFactoryEmptyFunction: IrSimpleFunctionSymbol?
  val setFactorySingletonFunction: IrSimpleFunctionSymbol?
  val setFactoryBuilderAddProviderFunction: IrSimpleFunctionSymbol
  val setFactoryBuilderAddCollectionProviderFunction: IrSimpleFunctionSymbol
  val setFactoryBuilderBuildFunction: IrSimpleFunctionSymbol
  val mapFactory: MapFactorySymbols
  val mapProviderFactory: MapFactorySymbols
  val mapLazyFactory: MapFactorySymbols
  val mapProviderLazyFactory: MapFactorySymbols
  val mapSuspendProviderFactory: MapFactorySymbols
}

internal abstract class BaseFrameworkSymbols : FrameworkSymbols {
  protected abstract val doubleCheck: IrClassSymbol
  protected abstract val setFactory: IrClassSymbol

  val doubleCheckCompanionObject by irLazy { doubleCheck.owner.companionObject()!!.symbol }

  override val setFactoryBuilder: IrClassSymbol by irLazy {
    setFactory.owner.nestedClasses.first { it.name.asString() == "Builder" }.symbol
  }

  override val setFactoryBuilderAddProviderFunction: IrSimpleFunctionSymbol by irLazy {
    setFactoryBuilder.requireSimpleFunction("addProvider")
  }

  override val setFactoryBuilderAddCollectionProviderFunction: IrSimpleFunctionSymbol by irLazy {
    setFactoryBuilder.requireSimpleFunction("addCollectionProvider")
  }

  override val setFactoryBuilderBuildFunction: IrSimpleFunctionSymbol by irLazy {
    setFactoryBuilder.requireSimpleFunction("build")
  }
}

internal class MetroFrameworkSymbols(
  private val builtinsFinder: CompatContext.DeclarationFinderCompat,
) : BaseFrameworkSymbols() {
  override val canonicalProviderType: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.metroProvider)!!
  }

  public override val doubleCheck by irLazy {
    builtinsFinder.findClass(ClassId(FqNames.metroRuntimeInternalPackage, "DoubleCheck".asName()))!!
  }

  val doubleCheckInvoke by irLazy { doubleCheck.requireSimpleFunction(StringNames.INVOKE) }
  val doubleCheckProvider by irLazy {
    doubleCheckCompanionObject.requireSimpleFunction("provider")
  }
  val doubleCheckSwitchingProvider by irLazy {
    doubleCheckCompanionObject.requireSimpleFunction(StringNames.SWITCHING_PROVIDER)
  }
  val doubleCheckLazy by irLazy { doubleCheckCompanionObject.requireSimpleFunction("lazy") }

  val singleCheckSwitchingProvider by irLazy {
    val singleCheck = builtinsFinder.findClass(ClassIds.metroSingleCheckSwitchingProvider)!!
    singleCheck.owner.companionObject()!!.symbol.requireSimpleFunction("provider")
  }

  private val providerOfLazy: IrClassSymbol by irLazy {
    builtinsFinder.findClass(
      ClassId(FqNames.metroRuntimeInternalPackage, "ProviderOfLazy".asName()),
    )!!
  }

  val providerOfLazyCompanionObject by irLazy {
    providerOfLazy.owner.companionObject()!!.symbol
  }

  val providerOfLazyCreate: IrSimpleFunctionSymbol by irLazy {
    providerOfLazyCompanionObject.requireSimpleFunction(StringNames.CREATE)
  }

  override val setFactory: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassId(FqNames.metroRuntimeInternalPackage, "SetFactory".asName()))!!
  }

  val setFactoryCompanionObject: IrClassSymbol by irLazy {
    setFactory.owner.companionObject()!!.symbol
  }

  override val setFactoryBuilderFunction: IrSimpleFunctionSymbol by irLazy {
    setFactoryCompanionObject.requireSimpleFunction("builder")
  }

  override val setFactoryEmptyFunction: IrSimpleFunctionSymbol by irLazy {
    setFactoryCompanionObject.requireSimpleFunction("empty")
  }

  override val setFactorySingletonFunction: IrSimpleFunctionSymbol by irLazy {
    setFactoryCompanionObject.requireSimpleFunction("singleton")
  }

  override val mapFactory: MapFactorySymbols =
    object : MapFactorySymbols() {
      override val factoryClass: IrClassSymbol by irLazy {
        builtinsFinder.findClass(
          ClassId(FqNames.metroRuntimeInternalPackage, "MapFactory".asName()),
        )!!
      }

      private val factoryCompanionObject: IrClassSymbol by irLazy {
        factoryClass.owner.companionObject()!!.symbol
      }

      override val builderFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("builder")
      }

      override val emptyFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("empty")
      }

      override val singletonFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("singleton")
      }
    }

  override val mapProviderFactory: MapFactorySymbols =
    object : MapFactorySymbols() {
      override val factoryClass: IrClassSymbol by irLazy {
        builtinsFinder.findClass(
          ClassId(FqNames.metroRuntimeInternalPackage, "MapProviderFactory".asName()),
        )!!
      }

      private val factoryCompanionObject: IrClassSymbol by irLazy {
        factoryClass.owner.companionObject()!!.symbol
      }

      override val builderFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("builder")
      }

      override val emptyFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("empty")
      }

      override val singletonFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("singleton")
      }
    }

  override val mapLazyFactory: MapFactorySymbols =
    object : MapFactorySymbols() {
      override val factoryClass: IrClassSymbol by irLazy {
        builtinsFinder.findClass(
          ClassId(FqNames.metroRuntimeInternalPackage, "MapLazyFactory".asName()),
        )!!
      }

      private val factoryCompanionObject: IrClassSymbol by irLazy {
        factoryClass.owner.companionObject()!!.symbol
      }

      override val builderFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("builder")
      }

      override val emptyFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("empty")
      }

      override val singletonFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("singleton")
      }
    }

  override val mapProviderLazyFactory: MapFactorySymbols =
    object : MapFactorySymbols() {
      override val factoryClass: IrClassSymbol by irLazy {
        builtinsFinder.findClass(
          ClassId(FqNames.metroRuntimeInternalPackage, "MapProviderLazyFactory".asName()),
        )!!
      }

      private val factoryCompanionObject: IrClassSymbol by irLazy {
        factoryClass.owner.companionObject()!!.symbol
      }

      override val builderFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("builder")
      }

      override val emptyFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("empty")
      }

      override val singletonFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("singleton")
      }
    }

  override val mapSuspendProviderFactory: MapFactorySymbols =
    object : MapFactorySymbols() {
      override val factoryClass: IrClassSymbol by irLazy {
        builtinsFinder.findClass(
          ClassId(FqNames.metroRuntimeInternalPackage, "MapSuspendProviderFactory".asName()),
        )!!
      }

      private val factoryCompanionObject: IrClassSymbol by irLazy {
        factoryClass.owner.companionObject()!!.symbol
      }

      override val builderFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("builder")
      }

      override val emptyFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("empty")
      }

      override val singletonFunction: IrSimpleFunctionSymbol by irLazy {
        factoryCompanionObject.requireSimpleFunction("singleton")
      }
    }

  // MapFunctionFactory is JS-only — see runtime/runtime/src/jsMain/.../MapFunctionFactory.kt.
  // Only access these symbols from code paths gated on `platform.isJs()`. Non-empty function maps
  // use the provider map factories and providerMapAsFunctions instead.
  val mapFunctionFactory: IrClassSymbol by irLazy {
    builtinsFinder.findClass(
      ClassId(FqNames.metroRuntimeInternalPackage, "MapFunctionFactory".asName()),
    )!!
  }

  private val mapFunctionFactoryCompanionObject: IrClassSymbol by irLazy {
    mapFunctionFactory.owner.companionObject()!!.symbol
  }

  val mapFunctionFactoryBuilder: IrClassSymbol by irLazy {
    mapFunctionFactory.owner.nestedClasses.first { it.name.asString() == "Builder" }.symbol
  }

  val mapFunctionFactoryBuilderFunction: IrSimpleFunctionSymbol by irLazy {
    mapFunctionFactoryCompanionObject.requireSimpleFunction("builder")
  }

  val mapFunctionFactoryEmptyFunction: IrSimpleFunctionSymbol by irLazy {
    mapFunctionFactoryCompanionObject.requireSimpleFunction("empty")
  }

  val mapFunctionFactoryBuilderBuildFunction: IrSimpleFunctionSymbol by irLazy {
    mapFunctionFactoryBuilder.requireSimpleFunction("build")
  }
}

internal class GuiceSymbols(
  private val builtinsFinder: CompatContext.DeclarationFinderCompat,
  metroFrameworkSymbols: MetroFrameworkSymbols,
) : FrameworkSymbols by metroFrameworkSymbols {
  val primitives = setOf(ClassIds.guiceProvider, ClassIds.jakartaProvider)

  override val canonicalProviderType: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.guiceProvider)!!
  }

  val asGuiceMembersInjector by irLazy {
    builtinsFinder
      .findFunctions(
        CallableId(
          FqNames.guiceInterop,
          StringNames.AS_GUICE_MEMBERS_INJECTOR.asName(),
        ),
      )
      .first()
  }

  val asMetroMembersInjector by irLazy {
    builtinsFinder
      .findFunctions(
        CallableId(
          FqNames.guiceInterop,
          StringNames.AS_METRO_MEMBERS_INJECTOR.asName(),
        ),
      )
      .first()
  }
}

internal class DaggerSymbols(
  private val builtinsFinder: CompatContext.DeclarationFinderCompat,
  metroFrameworkSymbols: MetroFrameworkSymbols,
) : BaseFrameworkSymbols() {
  val primitives =
    ClassIds.daggerPrimitives + setOf(ClassIds.javaxProvider, ClassIds.jakartaProvider)

  override val canonicalProviderType: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.daggerInternalProvider)!!
  }

  val jakartaProvider: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.jakartaProvider)!!
  }

  override val doubleCheck by irLazy {
    builtinsFinder.findClass(
      ClassId(FqNames.daggerInteropInternal, "DaggerInteropDoubleCheck".asName()),
    )!!
  }

  override val setFactory: IrClassSymbol by irLazy {
    builtinsFinder.findClass(ClassIds.daggerInternalSetFactory)!!
  }

  override val setFactoryBuilderFunction: IrSimpleFunctionSymbol by irLazy {
    // Static function in this case
    setFactory.functions.first {
      it.owner.nonDispatchParameters.size == 1 && it.owner.name == Names.builder
    }
  }

  override val setFactoryEmptyFunction: IrSimpleFunctionSymbol by irLazy {
    setFactory.requireSimpleFunction("empty")
  }

  // Dagger's SetFactory has no singleton() — fall back to the builder path
  override val setFactorySingletonFunction: IrSimpleFunctionSymbol? = null

  override val mapFactory: MapFactorySymbols =
    object : MapFactorySymbols() {
      override val factoryClass: IrClassSymbol by irLazy {
        builtinsFinder.findClass(
          ClassIds.daggerInternalMapFactory,
        )!!
      }

      override val builderFunction: IrSimpleFunctionSymbol by irLazy {
        // Static function in this case
        factoryClass.functions.first {
          it.owner.nonDispatchParameters.size == 1 && it.owner.name == Names.builder
        }
      }

      override val emptyFunction: IrSimpleFunctionSymbol by irLazy {
        // Static function in this case
        factoryClass.requireSimpleFunction("empty")
      }

      override val singletonFunction: IrSimpleFunctionSymbol? = null
    }

  override val mapProviderFactory: MapFactorySymbols =
    object : MapFactorySymbols() {
      override val factoryClass: IrClassSymbol by irLazy {
        builtinsFinder.findClass(
          ClassIds.daggerInternalMapProviderFactory,
        )!!
      }

      override val builderFunction: IrSimpleFunctionSymbol by irLazy {
        // Static function in this case
        factoryClass.functions.first {
          it.owner.nonDispatchParameters.size == 1 && it.owner.name == Names.builder
        }
      }

      override val emptyFunction: IrSimpleFunctionSymbol? = null

      override val singletonFunction: IrSimpleFunctionSymbol? = null
    }

  override val mapLazyFactory: MapFactorySymbols =
    object : MapFactorySymbols() {
      override val factoryClass: IrClassSymbol by irLazy {
        builtinsFinder.findClass(
          ClassId(FqNames.daggerRuntimeInternal, "MapLazyFactory".asName()),
        )!!
      }

      override val builderFunction: IrSimpleFunctionSymbol by irLazy {
        factoryClass.requireSimpleFunction("builder")
      }

      override val emptyFunction: IrSimpleFunctionSymbol by irLazy {
        factoryClass.requireSimpleFunction("empty")
      }

      override val singletonFunction: IrSimpleFunctionSymbol? = null
    }

  override val mapProviderLazyFactory: MapFactorySymbols =
    object : MapFactorySymbols() {
      override val factoryClass: IrClassSymbol by irLazy {
        builtinsFinder.findClass(
          ClassId(FqNames.daggerRuntimeInternal, "MapProviderLazyFactory".asName()),
        )!!
      }

      override val builderFunction: IrSimpleFunctionSymbol by irLazy {
        factoryClass.requireSimpleFunction("builder")
      }

      override val emptyFunction: IrSimpleFunctionSymbol by irLazy {
        factoryClass.requireSimpleFunction("empty")
      }

      override val singletonFunction: IrSimpleFunctionSymbol? = null
    }

  // Dagger has no SuspendProvider concept, so use Metro's runtime implementation.
  override val mapSuspendProviderFactory = metroFrameworkSymbols.mapSuspendProviderFactory

  val asDaggerInternalProvider by irLazy {
    builtinsFinder
      .findFunctions(
        CallableId(
          FqNames.daggerInteropInternal,
          StringNames.AS_DAGGER_INTERNAL_PROVIDER.asName(),
        ),
      )
      .single()
  }

  val asDaggerMembersInjector by irLazy {
    builtinsFinder
      .findFunctions(
        CallableId(
          FqNames.daggerInterop,
          StringNames.AS_DAGGER_MEMBERS_INJECTOR.asName(),
        ),
      )
      .first()
  }

  val asMetroMembersInjector by irLazy {
    builtinsFinder
      .findFunctions(
        CallableId(
          FqNames.daggerInterop,
          StringNames.AS_METRO_MEMBERS_INJECTOR.asName(),
        ),
      )
      .first()
  }
}
