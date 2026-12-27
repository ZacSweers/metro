// Copyright (C) 2026 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
package dev.zacsweers.sample.station

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metro.interop.dagger.asKotlinLazy
import dev.zacsweers.metrox.android.ActivityKey
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import jakarta.inject.Provider as JakartaProvider
import javax.inject.Provider as JavaxProvider

@Inject
@ActivityKey
@ContributesIntoMap(AppScope::class, binding<Activity>())
class MainActivity(factory: dagger.Lazy<MetroViewModelFactory>) : ComponentActivity() {
  private val viewModelFactory by factory.asKotlinLazy()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      CompositionLocalProvider(LocalMetroViewModelFactory provides viewModelFactory) {
        MaterialTheme { StationBrowser() }
      }
    }
  }
}

@Composable
private fun StationBrowser() {
  var selected by rememberSaveable { mutableStateOf<String?>(null) }
  val station = selected
  Column(Modifier.safeDrawingPadding().padding(24.dp)) {
    if (station == null) {
      val model = metroViewModel<StationListViewModel>()
      val names by produceState(emptySet<String>(), model) { value = model.names() }

      Text("Stations", style = MaterialTheme.typography.headlineMedium)

      for (name in names) {
        TextButton(onClick = { selected = name }) { Text(name) }
      }
    } else {
      val model =
        assistedMetroViewModel<StationViewModel, StationViewModel.Factory>(key = station) {
          create(station)
        }
      val routes by produceState("", model) { value = model.routes() }

      BackHandler { selected = null }
      Text(station, style = MaterialTheme.typography.headlineMedium)
      Text(routes)
      TextButton(onClick = { selected = null }) { Text("All stations") }
    }
  }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class StationListViewModel(private val stations: JavaxProvider<Stations>) : ViewModel() {
  suspend fun names(): Set<String> = stations.get().names()
}

@AssistedInject
class StationViewModel(
  @Assisted private val station: String,
  private val stations: JakartaProvider<Stations>,
) : ViewModel() {
  suspend fun routes(): String = stations.get().routesFor(station)

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(@Assisted station: String): StationViewModel
  }
}
