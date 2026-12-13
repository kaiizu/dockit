# DocKit

**PDF tools for Android. Offline, private, and simple.**

[![Latest release](https://img.shields.io/github/v/release/kaiizu/dockit?display_name=tag&sort=semver)](https://github.com/kaiizu/dockit/releases)
[![Release workflow](https://github.com/kaiizu/dockit/actions/workflows/release.yml/badge.svg)](https://github.com/kaiizu/dockit/actions/workflows/release.yml)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)

DocKit is a small Android app for everyday PDF work. Everything runs on the
device: no account, no upload, and no internet permission.

> The app interface is available in Spanish and English and follows the system language.

## Features

| Tool | What it does |
| --- | --- |
| **Merge** | Combine multiple PDFs into one, with drag-and-drop ordering. |
| **Split** | Split by ranges or create one PDF per page. |
| **Compress** | Reduce file size with balanced or maximum compression. |
| **Photos to PDF** | Turn gallery or camera photos into an A4 PDF. |
| **Word to PDF** | Convert `.docx` files offline. |
| **Scanner** | Detect page edges, correct perspective, apply filters, and export to PDF or JPG/ZIP. |
| **Inbox** | Receive PDFs and DOCX files from Android's Share and Open with menus. |

## Download

APKs are published on the [Releases](https://github.com/kaiizu/dockit/releases) page.

| Variant | ABIs | Size |
| --- | --- | --- |
| `DocKit-<version>-arm64.apk` | arm64-v8a | ~35 MB |
| `DocKit-<version>-universal.apk` | arm64-v8a, x86_64 | ~93 MB |

Use the arm64 build on modern phones. The universal build also works on
x86_64 emulators.

**Requirements:** Android 8.0 (API 26) or newer.

## Build

Requirements: JDK 17 and Android SDK 35.

```bash
./gradlew assembleDebug
./gradlew assembleRelease
```

On Windows, use `gradlew.bat`.

The default release build includes `arm64-v8a` and `x86_64`. To build the
smaller ARM64-only APK:

```bash
./gradlew assembleRelease -Pabi=arm64-v8a
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`.

## Signing

Release signing is configured outside the repository. Create
`keystore.properties` in the project root:

```properties
storeFile=keystore/dockit-release.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

`keystore.properties` and `keystore/` are ignored by Git. If the file is
missing, Gradle produces an unsigned release APK.

For GitHub Actions, add these repository secrets:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded keystore file |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias |
| `KEY_PASSWORD` | Key password |

PowerShell:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("keystore/dockit-release.jks"))
```

## Release workflow

The workflow in `.github/workflows/release.yml` runs on every push to `main`.
It reads `versionName` from `app/build.gradle.kts` and checks whether the
matching tag (`v<version>`) already has a release.

If the release does not exist, it:

1. Builds the universal and ARM64 APKs.
2. Generates `SHA256SUMS.txt`.
3. Creates a GitHub Release with the version tag and attaches the three files.

To publish a new version, update `versionCode` and `versionName` in
`app/build.gradle.kts`, commit, and push to `main`. Pushes that do not change
the version are skipped.

## Tests

```bash
./gradlew testDebugUnitTest connectedDebugAndroidTest
```

The instrumentation suite covers the PDF engines, Word conversion,
compression, protected PDFs, and the scanner pipeline.

## Project layout

```
app/src/main/java/com/dockit/app/
  core/   PDF engines, scanner, file storage
  data/   Models, recent files, operation state
  ui/     Compose screens, components, navigation
```

## Third-party notices

DocKit uses the following open-source projects:

| Project | License | Used for |
| --- | --- | --- |
| [PDFBox-Android](https://github.com/TomRoush/PdfBox-Android) | Apache-2.0 | PDF parsing and writing |
| [OpenCV](https://opencv.org/) | Apache-2.0 | Perspective correction and image filters |
| [TensorFlow Lite](https://www.tensorflow.org/lite) | Apache-2.0 | On-device inference |
| [DocAligner lcnet100](https://github.com/DocsaidLab/DocAligner) | Apache-2.0 | Document corner detection model |
| [AndroidX CameraX](https://developer.android.com/jetpack/androidx/releases/camera) | Apache-2.0 | Camera preview and capture |
| [Jetpack Compose](https://developer.android.com/jetpack/compose) | Apache-2.0 | User interface |
| [Coil](https://coil-kt.github.io/coil/) | Apache-2.0 | Image loading |
| [Reorderable](https://github.com/Calvin-LL/Reorderable) | Apache-2.0 | Drag-and-drop list ordering |
| [Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines) | Apache-2.0 | Asynchronous work |

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for the complete notices.

## License

MIT. See [LICENSE](LICENSE).
