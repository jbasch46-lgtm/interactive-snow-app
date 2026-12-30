# Interactive Snow App (SnowMapApp)

Android app (Kotlin, Jetpack Compose) that shows snow depth maps from the NOAA National Operational Hydrologic Remote Sensing Center (NOHRSC).

The app opens on the latest snow depth for the Northeast. The number at the top is the depth under the cross: drag the map, or tap a place to bring it under the cross. The buttons go back to the Northeast, find you, show the legend, and open the other days, units and maps.

Depths come from NOHRSC's hourly model grid (`zz_ssmv11036` files, about 1 km squares, kept for about a month). Older days and the other maps are NOHRSC's pictures.

## Layout
- `SnowMapApp/` – the Android Studio / Gradle project
- `tools/build_basemap.py` – rebuilds the state and coast lines (US Census and Natural Earth, public domain)
- `build_app.ps1` – builds a debug APK
- `install_run.ps1` – installs and launches the APK on a connected device
- `logcat.ps1`, `logcat2.ps1`, `screenshot.ps1` – device debugging helpers

## Build
Run the unit tests with `gradlew.bat testDebugUnitTest` from `SnowMapApp/`.

Open `SnowMapApp/` in Android Studio, or run `./build_app.ps1`.
Android Studio creates `local.properties` (the SDK path) on first open. It is not committed.
