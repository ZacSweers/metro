// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.metro.compiler.fir

import dev.zacsweers.metro.compiler.MetroIds
import dev.zacsweers.metro.compiler.NameAllocator
import dev.zacsweers.metro.compiler.generatedContextParameterName
import dev.zacsweers.metro.compiler.letIf
import dev.zacsweers.metro.compiler.memoize
import dev.zacsweers.metro.compiler.newName
import dev.zacsweers.metro.compiler.reserveName
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirResolvePhase
import org.jetbrains.kotlin.fir.resolve.isContextParameter
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.types.classId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames.UNDERSCORE_FOR_UNUSED_VAR

/** Reserve explicit names before naming unnamed context parameters in source order. */
internal class FunctionInputNames(inputs: List<FirCallableSymbol<*>>) {
  private val names = NameAllocator(preallocateKeywords = false)

  init {
    for (input in inputs) {
      names.reserveName(input.name)
    }
  }

  fun allocate(input: MetroFirValueParameter): Name {
    return if (input.symbol.name == UNDERSCORE_FOR_UNUSED_VAR) {
      names.newName(input.name)
    } else {
      input.name
    }
  }
}

internal interface MetroFirValueParameter {
  val symbol: FirCallableSymbol<*>
  val name: Name
  val contextKey: FirContextualTypeKey
  val isAssisted: Boolean

  companion object {
    operator fun invoke(
      session: FirSession,
      symbol: FirCallableSymbol<*>,
      name: Name? = null,
      wrapInProvider: Boolean = false,
      providerClassId: ClassId = MetroIds.ClassIds.metroProvider,
      stripLazyIfWrappedInProvider: Boolean = false,
      /**
       * Optional source for qualifier resolution, e.g. a property symbol for setter-based
       * injection.
       */
      qualifierSource: FirCallableSymbol<*>? = null,
      /**
       * Explicit override for hasDefault, used when the callable itself doesn't carry this info
       * (e.g. setter value parameters where the default lives on the property).
       */
      hasDefault: Boolean? = null,
    ): MetroFirValueParameter =
      object : MetroFirValueParameter {
        override val symbol = symbol
        override val name by memoize {
          name
            ?: symbol.name.letIf(
              symbol.isContextParameter() && symbol.name == UNDERSCORE_FOR_UNUSED_VAR,
            ) {
              symbol.resolvedReturnType.classId?.let { generatedContextParameterName(it) }
                ?: symbol.name
            }
        }
        override val isAssisted: Boolean by memoize {
          symbol.isAnnotatedWithAny(session, session.classIds.assistedAnnotations)
        }

        /**
         * Must be lazy because we may create this sooner than the [FirResolvePhase.TYPES] resolve
         * phase.
         */
        private val contextKeyLazy = memoize {
          FirContextualTypeKey.from(
            session,
            symbol,
            wrapInProvider = wrapInProvider,
            providerClassId = providerClassId,
            stripLazyIfWrappedInProvider = stripLazyIfWrappedInProvider,
            qualifierSource = qualifierSource,
            hasDefault = hasDefault,
          )
        }
        override val contextKey by contextKeyLazy

        override fun toString(): String {
          return buildString {
            append(name ?: symbol.name)
            if (isAssisted) {
              append(" (assisted)")
            }
            if (contextKeyLazy.isInitialized()) {
              append(": $contextKey")
            } else {
              append(": <uninitialized>")
            }
          }
        }
      }
  }
}
