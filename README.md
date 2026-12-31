<div align="center">
  <img src="Images/banner.png" alt="TenSei Upscale" width="100%">

  <h1>TenSei Upscale</h1>

  <p><strong>On-device AI image upscaling for Android.</strong><br>
  Enhance resolution, colour and detail locally - no account, no upload, no cloud processing.</p>

  <p>
    <a href="https://github.com/Koustubh12345/TenSei-Upscale-image/releases/latest"><img src="https://img.shields.io/badge/Download-Latest%20APK-111111?style=for-the-badge&logo=android&logoColor=white" alt="Download latest APK"></a>
    <img src="https://img.shields.io/badge/Version-4.0-FF5A2D?style=for-the-badge" alt="Version 4.0">
    <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 7.0 and above">
    <img src="https://img.shields.io/badge/License-Custom-555555?style=for-the-badge" alt="Custom license">
  </p>
</div>

## Overview

TenSei Upscale is a native Android application that increases image resolution and improves overall image quality directly on the phone. It uses **TenSeiNet**, a compact 2x upscaling model trained for this project and executed locally with ONNX Runtime. Small images can be enhanced up to 4x, while output size and colour correction are selected automatically for each photo.

The interface is built around a single workflow: choose a photo, tap **Enhance**, compare the result, and save or share it.

## Screenshots

<table>
  <tr>
    <td align="center" width="25%"><img src="Images/screenshots/01-home.jpg" alt="TenSei Upscale home screen" width="100%"></td>
    <td align="center" width="25%"><img src="Images/screenshots/02-photo-selected.jpg" alt="Photo selected for enhancement" width="100%"></td>
    <td align="center" width="25%"><img src="Images/screenshots/03-enhancing.jpg" alt="Enhancement in progress" width="100%"></td>
    <td align="center" width="25%"><img src="Images/screenshots/04-before-after.jpg" alt="Before and after comparison" width="100%"></td>
  </tr>
  <tr>
    <td align="center"><strong>Home</strong></td>
    <td align="center"><strong>Photo selected</strong></td>
    <td align="center"><strong>Enhancing</strong></td>
    <td align="center"><strong>Before / After</strong></td>
  </tr>
  <tr>
    <td align="center" width="25%"><img src="Images/screenshots/05-zoom-compare.jpg" alt="Zoomed before and after comparison" width="100%"></td>
    <td align="center" width="25%"><img src="Images/screenshots/06-sample-result.jpg" alt="Enhanced sample result" width="100%"></td>
    <td align="center" width="25%"><img src="Images/screenshots/07-history.jpg" alt="Enhancement history" width="100%"></td>
    <td align="center" width="25%"><img src="Images/screenshots/08-settings.jpg" alt="Application settings" width="100%"></td>
  </tr>
  <tr>
    <td align="center"><strong>Zoom compare</strong></td>
    <td align="center"><strong>Sample result</strong></td>
    <td align="center"><strong>History</strong></td>
    <td align="center"><strong>Settings</strong></td>
  </tr>
</table>

## Features

| Feature | Description |
| --- | --- |
| **TenSeiNet upscaling** | A purpose-built compact model for 2x enhancement, with up to 4x output for small images. |
| **Automatic size and colour** | Output dimensions, exposure, contrast, white balance and colour are adjusted for each image. |
| **Fully on-device** | Photos are processed locally and are not uploaded to a server. |
| **Before / After comparison** | Drag the divider to compare the original and enhanced image in the same view. |
| **Zoom inspection** | Pinch or double-tap to inspect fine detail at high magnification. |
| **Progress and cancellation** | Enhancement progress, estimated time remaining and cancellation are shown during processing. |
| **History** | Recent results are stored in the app for quick access, download or deletion. |
| **Flexible saving** | Save to the gallery automatically or manually, in Auto, JPG or PNG format. |
| **Share and full view** | Open the enhanced image at full size or share it directly from the result screen. |
| **In-app updates** | Check for the latest GitHub release and download updates from inside the app. |
| **Haptic feedback** | Optional vibration on tap, configurable in Settings. |

## How It Works

1. Select a JPG, PNG or WebP image from the gallery.
2. TenSei Upscale analyses the image and chooses the output size and colour correction automatically.
3. TenSeiNet performs the upscaling on the device through ONNX Runtime.
4. Compare the original and enhanced versions with the slider and zoom controls.
5. Save the result to the gallery or share it with another app.

## Download

Download the latest build from the [Releases](https://github.com/Koustubh12345/TenSei-Upscale-image/releases/latest) page.

| Build | Recommended for |
| --- | --- |
| `TenSei-Upscale-arm64-v8a.apk` | Most modern Android phones |
| `TenSei-Upscale-armeabi-v7a.apk` | Older 32-bit Android phones |

Android may ask for permission to install apps from your browser or file manager. Allow it only for the source you downloaded the APK from.

## Requirements

- Android 7.0 (API 24) or newer
- ARM64 or ARMv7 device, depending on the APK variant
- No account or internet connection required for image enhancement

Internet access is used only when checking for and downloading application updates.

## Technology

| Area | Technology |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| Image model | TenSeiNet, ONNX |
| Inference | ONNX Runtime for Android |
| Image loading | Coil |
| Concurrency | Kotlin Coroutines |
| Architecture | ViewModel-driven single-activity application |

## Project Structure

```text
TenSei-Upscale-image/
|-- app/
|   |-- src/main/java/com/tensei/upscale/
|   |   |-- data/       History, settings and update handling
|   |   |-- engine/     Upscaling and colour grading
|   |   `-- ui/         Compose screens, components and theme
|   `-- src/main/assets/
|       `-- tenseinet_x2.onnx
|-- Images/             Banner and README screenshots
|-- scripts/            Release and APK helper scripts
`-- training/           TenSeiNet training code and model files
```

## Building From Source

Requirements:

- JDK 21
- Gradle 9.3.1
- Android SDK 36

Build the release APKs:

```bash
gradle assembleRelease
```

To sign a release build with your own key, create `keystore.properties` in the project root:

```properties
storeFile=path/to/keystore.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

Keep `keystore.properties` and signing keys private. Never commit them to a public repository.

## TenSeiNet

TenSeiNet is a compact 2x upscaling network of approximately 60,000 parameters, trained from scratch for this project. The Android application loads the exported model from `app/src/main/assets/tenseinet_x2.onnx`. Training code and additional model details are available in the [`training`](training) directory.

## Community

- Telegram: [@getthefckoutofheree](https://t.me/getthefckoutofheree)
- Telegram channel: [GetTheFuckoutofhear](https://t.me/GettheFuckoutofhear)
- Mods channel: [TenseiMods](https://t.me/TenseiMods)
- GitHub: [Koustubh12345](https://github.com/Koustubh12345)

## License

Copyright (c) 2026 Koustubh Gaikwad (TenSei). All rights reserved.

This source code is provided for educational and review purposes only. Explicit written permission from the author is required before using, modifying or distributing this software for commercial or public purposes. See [LICENSE](LICENSE) for the full terms.

<div align="center">
  <strong>TenSei Upscale</strong><br>
  Created by Koustubh Gaikwad (TenSei)
</div>
