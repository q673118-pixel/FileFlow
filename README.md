# FileFlow Beta 1.0

FileFlow is an Android file manager built with Kotlin, Jetpack Compose and Material 3. Its visual language follows the MathFlow project: Material You surfaces, the purple `#6750A4` accent, 22–30 dp rounded cards, 18 dp horizontal spacing, light/dark color schemes and restrained Compose transitions.

## Current beta scope
- Select a folder using Android Storage Access Framework (SAF).
- Browse child folders and files.
- Search names in the current folder.
- Create folders.
- Rename and delete selected items.
- View file size and modification time.
- Light/dark theme.

This is an early functional beta, not yet a feature-complete replacement for a system file manager. Copy/move, ZIP handling, media preview, favorites persistence and global indexing are not claimed as implemented in this first build.

## Build variants
- `debug`: debuggable developer build.
- `release`: minified user build (R8 + resource shrinking).
- `benchmark`: separately installable, non-debuggable optimized app variant based on Release, with profiling enabled for Macrobenchmark. It is the performance-focused APK, not the test harness.
- `:benchmark`: separate Macrobenchmark instrumentation module. It measures the app; it is not the optimized app itself.

The CI beta variants are signed with the Android debug signing key so they can be installed for testing. This is not a Play Store signing setup. Before public store publication, configure a private release keystore in GitHub Actions secrets.

## Build locally
Requires JDK 17, Android SDK 35 and Gradle 8.9.

```bash
gradle --no-daemon :app:assembleDebug :app:assembleRelease :app:assembleBenchmark
```

## Performance tests
Macrobenchmark requires a connected physical Android device and must measure a non-debuggable, profileable target variant. Run on a device with:

```bash
gradle --no-daemon :benchmark:connectedBenchmarkAndroidTest
```

The GitHub Actions workflow builds APK artifacts. It does not claim to produce real device benchmark measurements on a generic hosted runner.

## Storage access
FileFlow uses the Android Storage Access Framework. It does not request broad `MANAGE_EXTERNAL_STORAGE` access. Android provider permissions and scoped-storage limitations apply.
