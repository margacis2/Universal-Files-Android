# Contributing to Universal Files

Thank you for your interest in contributing to **Universal Files** (`Universal-Files-Android`)!

## Core Project Principles

Before submitting an issue or pull request, please keep these principles in mind:

1. **Legitimate Android APIs Only** — Universal Files must never rely on root access, ADB, USB/wireless debugging, Shizuku, companion helper apps, or security exploits/bypasses.
2. **Honest Compatibility Reporting** — Never claim that `Android/data` or `Android/obb` is accessible on Android versions or OEM builds that block access. Surface OS restrictions transparently.
3. **Privacy First** — No analytics, no tracking, no advertisements, no `INTERNET` permission, and no telemetry of any kind.
4. **Broad Compatibility** — Target Android API 23 through the latest stable SDK, with clean fallbacks when system `DocumentsUI` or OEM components are disabled or absent.

## Getting Started

1. Fork the repository and create a topic branch from `main`.
2. Open the project in Android Studio (Meerkat or newer) or build via Gradle:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
3. Follow standard Kotlin conventions and Material 3 design tokens (`MaterialTheme.colorScheme`, `MaterialTheme.typography`).
4. Include unit tests (and instrumentation tests when modifying Android framework / intent resolution behavior).

## Device Compatibility Reports

If you test Universal Files on a new manufacturer or Android version (especially Android 13, 14, 15, or 16), please open an issue or pull request updating the compatibility matrix in `README.md` with:
- Device manufacturer and model
- Android version and API level
- Installed `DocumentsUI` / system file manager packages
- Observed behavior for each test case (System File Manager, Internal Storage, Downloads, `Android/data`, `Android/obb`, SAF folder/file selection, persistence)

## Pull Request Checklist

- [ ] Code compiles cleanly with `./gradlew assembleDebug`
- [ ] All unit tests pass with `./gradlew testDebugUnitTest`
- [ ] No new permissions added without clear justification and documentation
- [ ] No hardcoded manufacturer-only component names used as the sole launch path
- [ ] Documentation updated where behavior or supported devices changed

By contributing, you agree that your contributions will be licensed under the [MIT License](LICENSE).
