# Interactive Snow App (SnowMapApp)

Android app (Kotlin, Jetpack Compose) that shows snow depth maps from the NOAA National Operational Hydrologic Remote Sensing Center (NOHRSC).

## Layout
- `SnowMapApp/` – the Android Studio / Gradle project
- `build_app.ps1` – builds a debug APK
- `install_run.ps1` – installs and launches the APK on a connected device
- `logcat.ps1`, `logcat2.ps1`, `screenshot.ps1` – device debugging helpers

## Build
Open `SnowMapApp/` in Android Studio, or run `./build_app.ps1`.
Android Studio creates `local.properties` (the SDK path) on first open. It is not committed.
