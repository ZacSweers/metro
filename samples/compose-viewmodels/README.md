# Compose ViewModels Sample

This sample demonstrates how to use Metro for ViewModel injection in a multi-module Compose Multiplatform app with Compose Navigation.

## Module Structure

```
compose-viewmodels/
├── app/             # Multiplatform library module (shared UI + platform entry points)
├── androidApp/      # Android application shell
├── desktopApp/      # JVM/desktop application shell
├── screen-home/     # Home screen with standard ViewModel injection
├── screen-details/  # Details screen with manual assisted ViewModel injection
└── screen-settings/ # Settings screen with assisted ViewModel injection
```

## Running

- **Android**: `./gradlew -p samples :compose-viewmodels:androidApp:installDebug`
- **Desktop**: `./gradlew -p samples :compose-viewmodels:desktopApp:run`

## Key Concepts

### Standard ViewModel Injection

ViewModels are contributed to a multibinding map using `@ContributesIntoMap` and `@ViewModelKey`:

```kotlin
@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class HomeViewModel : ViewModel() {
  // ...
}
```

Then injected via Compose:

```kotlin
@Composable
fun HomeScreen(viewModel: HomeViewModel = metroViewModel()) {
  // ...
}
```

### Assisted ViewModel Injection

For ViewModels that need runtime parameters, use assisted injection:

```kotlin
@AssistedInject
class DetailsViewModel(@Assisted val data: String) : ViewModel() {
  // ...

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(AppScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(@Assisted data: String): DetailsViewModel
  }
}
```

Then injected via Compose:

```kotlin
@Composable
fun DetailsScreen(
  data: String,
  viewModel: DetailsViewModel =
    assistedMetroViewModel<DetailsViewModel, DetailsViewModel.Factory> { create(data) },
) {
  // ...
}
```

### Graph Structure

- `AppGraph` - App-scoped graph that extends `ViewModelGraph`
- `ViewModelGraph` - Exposes the ViewModel multibindings and `MetroViewModelFactory`
- `LocalMetroViewModelFactory` - CompositionLocal that provides the graph’s `MetroViewModelFactory` to the screens
