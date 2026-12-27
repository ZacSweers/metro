// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(ExperimentalMetroCoroutinesApi::class)

package dev.zacsweers.sample.station

import android.app.Application
import android.content.res.AssetManager
import androidx.lifecycle.ViewModel
import com.google.inject.Provider as GuiceProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.ExperimentalMetroCoroutinesApi
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.SuspendLazy
import dev.zacsweers.metro.createGraphFactory
import dev.zacsweers.metrox.android.MetroAppComponentProviders
import dev.zacsweers.metrox.android.MetroApplication
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import kotlin.reflect.KClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class StationApp : Application(), MetroApplication {
  override val appComponentProviders by lazy {
    createGraphFactory<AppGraph.Factory>().create(assets)
  }
}

@DependencyGraph(AppScope::class)
interface AppGraph : MetroAppComponentProviders, ViewModelGraph {
  @Provides
  @SingleIn(AppScope::class)
  suspend fun routes(assets: GuiceProvider<AssetManager>): Map<String, String> =
    withContext(Dispatchers.IO) {
      assets.get().open("stations.txt").bufferedReader().useLines { lines ->
        lines.associate { it.substringBefore('|') to it.substringAfter('|') }
      }
    }

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides assets: AssetManager): AppGraph
  }
}

@Inject
class Stations(private val routes: SuspendLazy<Map<String, String>>) {
  suspend fun names(): Set<String> = routes.await().keys

  suspend fun routesFor(station: String): String = routes.await().getValue(station)
}

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class StationViewModelFactory(
  override val viewModelProviders: Map<KClass<out ViewModel>, () -> ViewModel>,
  override val manualAssistedFactoryProviders:
    Map<KClass<out ManualViewModelAssistedFactory>, () -> ManualViewModelAssistedFactory>,
) : MetroViewModelFactory()
