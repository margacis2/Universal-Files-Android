# Universal Files (`Universal-Files-Android`)

**Universal Files** is a lightweight, privacy-first, open-source Android application built with Kotlin, Jetpack Compose, and Material 3. It serves as a clean, reliable gateway to Android's built-in system file manager (`DocumentsUI` or equivalent system providers) and the Storage Access Framework (SAF), without requiring root access, ADB, USB/wireless debugging, Shizuku, or helper apps.

---

## Key Features

- **System File Manager Launcher**: Automatically discovers installed `DocumentsUI` packages (`com.google.android.documentsui`, `com.android.documentsui`), `DocumentsProvider`s, and documented system file manager intents (`ACTION_VIEW` with `vnd.android.document/root` and `vnd.android.document/directory`, `CATEGORY_APP_FILES`, `ACTION_VIEW_DOWNLOADS`), with graceful fallbacks when a launcher activity is disabled by the OS/OEM.
- **Storage & Quick Access**:
  - **STORAGE**: Internal Storage, External SD Card (with dynamic `StorageManager` / `StorageStatsManager` / `StatFs` volume detection)
  - **QUICK ACCESS**: `Android/data`, `Android/obb`, `Downloads`, `Documents`, `Pictures`, `Movies`, `Music`
  - **TOOLS**: `Open System File Manager`, `Select Folder` (`ACTION_OPEN_DOCUMENT_TREE`), `Select File` (`ACTION_OPEN_DOCUMENT`), `Storage Information`, `About`
- **Honest `Android/data` and `Android/obb` Handling**:
  - Uses `DeviceCompatibilityManager` to report exact compatibility status (`Supported`, `Partially supported`, `Restricted by Android`, or `Unavailable`).
  - Attempts legitimate system `DocumentsUI` directory viewing when available, never uses exploits or silent bypasses, and clearly explains OS/manufacturer restrictions when blocked.
- **Built-in SAF Browser & Persistent Access**:
  - Grant persistent folder permissions via `ACTION_OPEN_DOCUMENT_TREE` (with `EXTRA_INITIAL_URI` on API 26+).
  - Browse folders, create subdirectories and files (`DocumentsContract.createDocument` and `ACTION_CREATE_DOCUMENT`), rename, delete, open files via `ACTION_VIEW`, and revoke persisted URI grants.
  - Inspect app-specific directories (`filesDir`, `cacheDir`, `getExternalFilesDirs`, `obbDirs`) without storage permissions.
- **Privacy & Security**:
  - **100% offline** — no `INTERNET` permission declared.
  - Zero analytics, zero tracking, zero ads, and zero intrusive runtime permission prompts.

---

## Compatibility Support (API 23–36)

- **Minimum SDK**: API 23 (Android 6.0 Marshmallow)
- **Target / Compile SDK**: API 36 (Android 16)
- **Primary Focus**: Android 13 (API 33), Android 14 (API 34), Android 15 (API 35), Android 16 (API 36)

### `Android/data` and `Android/obb` Behavior by Android Version

| Android Version | API Level | SAF Tree (`ACTION_OPEN_DOCUMENT_TREE`) | System `DocumentsUI` (`ACTION_VIEW`) | Status Reported |
|---|---|---|---|---|
| Android 6.0 – 10 | 23 – 29 | Allowed | Allowed | `Supported` (or `Partially supported` if no viewer) |
| Android 11 – 12L | 30 – 32 | Blocked by OS for root `Android/data` & `Android/obb` | May open depending on OEM / `DocumentsUI` | `Partially supported` / `Restricted by Android` |
| Android 13 | 33 | Blocked by OS | May open on some builds; subject to Play/OEM updates | `Partially supported` / `Restricted by Android` |
| Android 14 – 16 | 34 – 36 | Blocked by OS | Restricted at provider/OEM level; viewer attempt offered if exposed | `Restricted by Android` |

> **Note:** Universal Files never promises `Android/data` or `Android/obb` access on devices where Android or the manufacturer blocks it.

---

## Architecture

```
app/src/main/java/com/universalfiles/app/
├── UniversalFilesApplication.kt      # App initialization & dependency wiring
├── MainActivity.kt                   # Edge-to-edge host, SAF activity result contracts, navigation
├── compat/
│   ├── CompatibilityModels.kt        # Report, volume, provider, file manager & status models
│   ├── CompatibilityEvaluator.kt     # Pure Kotlin API 23–36 compatibility rules
│   ├── DeviceCompatibilityManager.kt # PackageManager, DocumentsProvider & StorageManager inspection
│   ├── StorageTarget.kt              # Home targets & DocumentsContract URI helpers
│   └── SystemFileManagerLauncher.kt  # Multi-tier intent launcher & SAF intent builders
├── storage/
│   ├── StorageModels.kt              # PersistedFolder, SafDocumentItem, AppFolderInfo
│   └── SafStorageRepository.kt       # Persistable URI grants & URI-based document operations
└── ui/
    ├── UniversalFilesViewModel.kt    # StateFlow-driven UDF state management
    ├── common/Formatters.kt          # Byte & timestamp formatters
    ├── components/Components.kt      # Reusable Material 3 cards, chips & dialogs
    ├── home/HomeScreen.kt            # Responsive Storage, Quick Access & Tools home screen
    ├── browser/SafBrowserScreen.kt   # SAF tree browser (create, rename, delete, view)
    ├── storageinfo/StorageInfoScreen.kt # Device diagnostics, volumes & URI grants
    ├── about/AboutScreen.kt          # Theme selector, privacy & MIT license info
    └── theme/                        # Material 3 dynamic & fallback light/dark themes
```

---

## Build & Installation Instructions

### Prerequisites

- **JDK 17**
- **Android Studio** (Meerkat / Ladybug or newer) or Android SDK with Platform **API 36** and Build-Tools **34.0.0+**

### Clone & Build

```bash
git clone https://github.com/<your-org>/Universal-Files-Android.git
cd Universal-Files-Android
```

Ensure `local.properties` points to your Android SDK (Android Studio generates this automatically):

```properties
sdk.dir=/path/to/Android/Sdk
```

Build the debug APK:

```bash
./gradlew assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`

Install onto a connected device:

```bash
./gradlew installDebug
```

### Release Build Instructions

Build the R8-minified, resource-shrunk release APK:

```bash
./gradlew assembleRelease
```

Output (unsigned): `app/build/outputs/apk/release/app-release-unsigned.apk`

To produce a signed release APK/AAB for distribution, configure a `signingConfigs.release` block in `app/build.gradle.kts` using a local `keystore.properties` file (already excluded in `.gitignore`) or Android Studio's **Build → Generate Signed Bundle / APK**.

---

## Running Tests

### JVM Unit Tests

```bash
./gradlew testDebugUnitTest
```

Covers:
- `CompatibilityEvaluatorTest` (6 tests): API 23–36 rules, OEM matrix, `DocumentsUI` priority, missing provider/viewer cases
- `StorageTargetTest` (3 tests): target URI ids, restricted path flags, mounted/unmounted SD card targets
- `FormattersTest` (2 tests): byte size formatting and timestamp edge cases

### Device / Emulator Instrumentation Tests

```bash
./gradlew connectedDebugAndroidTest
```

*(Ensure the device screen is awake and unlocked when running Compose UI tests in `UniversalFilesUiTest`.)*

---

## Testing Results

### Automated Checks Executed

| Suite / Build | Scope | Result | Notes |
|---|---|---|---|
| `testDebugUnitTest` | 11 JVM unit tests (`CompatibilityEvaluatorTest`, `StorageTargetTest`, `FormattersTest`) | **11/11 Passed** | Covers API 23–36 logic & models |
| `assembleDebug` | Full debug APK compilation & packaging | **Passed** | Zero Kotlin compiler warnings |
| `assembleRelease` | R8 minification, resource shrinking & `lintVitalRelease` | **Passed** | Zero errors |
| `DeviceCompatibilityIntegrationTest` (on `LAVA LZX419`, Android 15 / API 35) | `DeviceCompatibilityManager`, `DocumentsProvider` discovery, `StorageVolume`s, SAF intent builders, `DocumentUriHelper`, app-specific folders | **4/4 Passed** | Executed on physical hardware |
| `UniversalFilesUiTest` (on `LAVA LZX419`, Android 15 / API 35) | Live Activity Compose UI tree verification & navigation across Home, Storage Info, and About | **2/2 Passed** | Executed on unlocked physical hardware |

### Device Compatibility Matrix

| Device | Android Version (API) | System File Manager (`DocumentsUI`) | Internal Storage / Downloads | `Android/data` & `Android/obb` | SAF Folder / File / Persistence |
|---|---|---|---|---|---|
| **LAVA LZX419** | Android 15 (API 35) | `com.google.android.documentsui` detected (`LauncherActivity` disabled; `FilesActivity` & `ViewDownloadsActivity` enabled); `com.google.android.apps.nbu.files` also installed | Verified live on device: tapping `Internal Storage` opens `com.google.android.documentsui` `FilesActivity` | Verified live on device: `Android/data` opens in `FilesActivity` listing subdirectories on this build; labeled `Restricted by Android` due to API 35 OS policy | SAF intent builders & app-specific storage verified (`4/4` integration + `2/2` UI tests) |
| Google Pixel | Android 13 – 16 | *Not yet tested on hardware* | *Not yet tested on hardware* | *Not yet tested on hardware* | *Not yet tested on hardware* |
| Samsung | Android 13 – 16 | *Not yet tested on hardware* | *Not yet tested on hardware* | *Not yet tested on hardware* | *Not yet tested on hardware* |
| Xiaomi / Redmi | Android 13 – 16 | *Not yet tested on hardware* | *Not yet tested on hardware* | *Not yet tested on hardware* | *Not yet tested on hardware* |
| OnePlus / OPPO / Vivo | Android 13 – 16 | *Not yet tested on hardware* | *Not yet tested on hardware* | *Not yet tested on hardware* | *Not yet tested on hardware* |
| Motorola / Nothing | Android 13 – 16 | *Not yet tested on hardware* | *Not yet tested on hardware* | *Not yet tested on hardware* | *Not yet tested on hardware* |

Community PRs adding verified test results on additional devices and Android versions are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md).

---

## Open-Source & Governance Files

- [LICENSE](LICENSE) — MIT License
- [CONTRIBUTING.md](CONTRIBUTING.md) — Contribution guidelines & device report template
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — Contributor Covenant v2.1
- [SECURITY.md](SECURITY.md) — Offline threat model & vulnerability reporting policy
