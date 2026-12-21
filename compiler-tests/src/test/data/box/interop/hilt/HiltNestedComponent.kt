// ENABLE_HILT_INTEROP
// ENABLE_DAGGER_INTEROP

import dagger.Module
import dagger.Provides as DaggerProvides
import dagger.hilt.DefineComponent
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Scope

@Scope @Retention(AnnotationRetention.RUNTIME) annotation class FeatureScoped

class Feature {
  @FeatureScoped @DefineComponent(parent = SingletonComponent::class) interface Component

  @Module
  @InstallIn(Component::class)
  class Bindings {
    @DaggerProvides fun label(): String = "OK"
  }
}

@FeatureScoped
@DependencyGraph(FeatureScoped::class)
interface FeatureGraph {
  val label: String
}

fun box(): String = createGraph<FeatureGraph>().label
