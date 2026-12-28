/*
 * Copyright (C) 2014 The Dagger Authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package dev.zacsweers.metro.internal

import dev.zacsweers.metro.Provider
import kotlin.js.JsStatic
import kotlin.jvm.JvmStatic

/**
 * A [Factory] implementation used to implement [Set] bindings. This factory always returns a new
 * [Set] instance for each call to [invoke] (as required by [Factory]) whose elements are populated
 * by subsequent calls to their [Provider.invoke] methods.
 */
public class SetFactory<T : Any>
private constructor(
  private val individualProviders: List<Provider<T>>,
  private val collectionProviders: List<Provider<out Collection<T>>>,
) : Factory<Set<T>> {
  /**
   * A builder to accumulate `Provider<T>` and `Provider<Collection<T>>` instances. These are only
   * intended to be single-use and from within generated code. Do *NOT* add providers after calling
   * [build].
   */
  public class Builder<T : Any>
  internal constructor(individualProviderSize: Int, collectionProviderSize: Int) {
    private val individualProviders: MutableList<Provider<T>> = presizedList(individualProviderSize)
    private val collectionProviders: MutableList<Provider<out Collection<T>>> =
      presizedList(collectionProviderSize)

    public fun addProvider(individualProvider: Provider<T>): Builder<T> {
      individualProviders.add(individualProvider)
      return this
    }

    public fun addCollectionProvider(collectionProvider: Provider<out Collection<T>>): Builder<T> {
      collectionProviders.add(collectionProvider)
      return this
    }

    /**
     * Builds the factory. Equal providers are allowed because a valid graph can contribute them,
     * like two bound instances with equal values. Set semantics collapse their equal elements.
     */
    public fun build(): SetFactory<T> {
      return SetFactory(individualProviders, collectionProviders)
    }
  }

  /**
   * Matches a direct set request. Evaluate collection providers first so we can size the set.
   * An individual provider can change a collection before we add its elements.
   */
  override fun invoke(): Set<T> {
    val collections =
      if (collectionProviders.isEmpty()) {
        emptyList()
      } else {
        collectionProviders.map { it() }
      }
    val capacity = individualProviders.size + collections.sumOf { it.size }

    return buildSet(capacity) {
      // Keep the loops simple until measurements justify Dagger's indexed loops.
      for (provider in individualProviders) {
        add(provider())
      }

      for (collection in collections) {
        addAll(collection)
      }
    }
  }

  public companion object {
    private val EMPTY_FACTORY: Factory<Set<Any>> = InstanceFactory(emptySet())

    @JvmStatic
    @JsStatic
    public fun <T> empty(): Factory<Set<T>> {
      @Suppress("UNCHECKED_CAST")
      return EMPTY_FACTORY as Factory<Set<T>>
    }

    /**
     * Returns a [Factory] for a [Set] containing exactly one element, sourced from [provider]. Each
     * [invoke] call invokes [provider] once and wraps the result in a fresh single-element set.
     *
     * Equivalent to [builder] with one individual provider but skips the [Builder] allocation.
     */
    @JvmStatic
    @JsStatic
    public fun <T : Any> singleton(provider: Provider<T>): Factory<Set<T>> =
      SingletonSetFactory(provider)

    /**
     * Constructs a new [Builder] for a [SetFactory] with `individualProviderSize` individual
     * `Provider<T>` and `collectionProviderSize` `Provider<Collection<T>>` instances.
     */
    @JvmStatic
    @JsStatic
    public fun <T : Any> builder(
      individualProviderSize: Int,
      collectionProviderSize: Int,
    ): Builder<T> {
      return Builder(individualProviderSize, collectionProviderSize)
    }
  }
}

private class SingletonSetFactory<T : Any>(private val provider: Provider<T>) : Factory<Set<T>> {
  override fun invoke(): Set<T> = SingletonSet(provider())
}
