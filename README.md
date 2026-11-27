# FileFlow Beta 1.1

FileFlow is an Android file manager built with Kotlin, Jetpack Compose and Material 3.

## UI architecture
The UI is split into independent source files:
- `MainActivity.kt` — Android entry point, folder picker and special-access request.
- `ui/FileFlowApp.kt` — app state, navigation and screens.
- `ui/components/FileComponents.kt` — reusable file rows, cards and dialogs.
- `ui/theme/FileFlowTheme.kt` — light and dark Material 3 color schemes.
- `data/StorageRepository.kt` — file listing and file operations.
- `data/FileEntry.kt` — shared file model.

The visual system follows MathFlow: purple Material 3 palette, 18 dp page gutters, rounded surfaces, consistent icon buttons, spring-based page transitions and subtle item animations.

## Storage access
FileFlow supports two modes:
- **All-files access** — requests Android's special `MANAGE_EXTERNAL_STORAGE` permission and browses shared internal storage.
- **SAF fallback** — if the special permission is declined, the user can select one folder and browse that folder tree.

Android still restricts other apps' private directories, including `Android/data`. This permission does not bypass Android's protected storage areas.

For Google Play distribution, the all-files permission is subject to Google's restricted-permission policy. Use the SAF fallback if the app's distribution channel or use case does not qualify.

## Build variants
- `debug`: developer build.
- `release`: minified build with R8 and resource shrinking.
- `benchmark`: separate profileable app variant based on Release.
- `:benchmark`: separate Macrobenchmark instrumentation module.

The Kotlin source is separated into multiple files, but Gradle compiles them together into the same application. The Debug, Release and Benchmark APKs remain separate build outputs.

## Build
Requires JDK 17, Android SDK 35 and Gradle 8.9.

```bash
gradle --no-daemon :app:assembleDebug :app:assembleRelease :app:assembleBenchmark
```

Real Macrobenchmark measurements require a connected physical Android device.
