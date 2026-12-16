# ClawBot Flutter module (`ui/`)

Flutter module embedded in the ClawBot Android app through Flutter's
add-to-app workflow. The Android build includes it via
`ui/.android/include_flutter.groovy` (pulled in from `settings.gradle.kts`)
and the app module depends on `project(":flutter")`.

## Requirements

- Flutter **3.50.1** (pinned — matches CI, `.cnb.yml`, and `CLAUDE.md`)
- JDK **21** for the Android host build

## Entry points

- `lib/main_standard.dart` — standard edition (the shipped release flavor,
  built as `assembleProductionStandardRelease`)
- `lib/main.dart` — default/dev entry point

## Common commands

```bash
cd ui
flutter pub get --enforce-lockfile   # use --enforce-lockfile, not plain get
flutter analyze
flutter test
```

## Project layout

- `lib/` — application code (pages, widgets, agent UI, localization)
- `test/` — widget and unit tests (wired into PR CI in `.github/workflows/ci.yml`)
- `assets/`, `shaders/`, `web/` — bundled resources
- `l10n.yaml` + `lib/l10n/` — localization; English is canonical

## CI

Every pull request runs `flutter test`, `flutter analyze`, and a debug APK
build against this module (see `.github/workflows/ci.yml`). Release builds
gate on Android unit tests before assembling — see `SECURITY.md` and
`scripts/build-local-release.sh`.
