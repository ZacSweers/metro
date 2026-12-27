# Station

Station exists only to generate Baseline Profiles for Metro's Android libraries. The AndroidX test opens the station list, selects a station and returns to the list. This exercises activity injection, scoped suspend providers, Compose ViewModels and the Dagger, Guice, Javax and Jakarta adapters.

Run `./scripts/regenerate-baseline-profiles.sh` from the repository root to update the profiles for `runtime`, `runtime-coroutines`, `metrox-android`, `metrox-viewmodel`, and `metrox-viewmodel-compose`.
