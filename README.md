<div align="center">

<img src="Images/banner.png" alt="TenSei Upscale" width="100%">

# TenSei Upscale

**On-device AI image upscaling for Android.**<br>
Sharper photos and artwork, automatic color, and nothing ever uploaded.

<a href="https://github.com/Koustubh12345/TenSei-Upscale-image/releases/latest"><img src="https://img.shields.io/badge/Download-Latest%20APK-111111?style=for-the-badge&logo=android&logoColor=white" alt="Download latest APK"></a>
<a href="#support"><img src="https://img.shields.io/badge/Support-Google%20Pay-F4471D?style=for-the-badge&logo=googlepay&logoColor=white" alt="Support with Google Pay"></a>

<img src="https://img.shields.io/github/v/release/Koustubh12345/TenSei-Upscale-image?style=flat-square&color=F4471D" alt="Latest release">
<img src="https://img.shields.io/github/downloads/Koustubh12345/TenSei-Upscale-image/total?style=flat-square&color=111111" alt="Downloads">
<img src="https://img.shields.io/github/stars/Koustubh12345/TenSei-Upscale-image?style=flat-square&color=111111" alt="Stars">
<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square" alt="Android 7.0 and above">

[Features](#features) · [Download](#download) · [How it works](#how-it-works) · [Build](#building-from-source) · [Support](#support)

</div>

---

## Overview

TenSei Upscale is a native Android application that increases image resolution and improves overall image quality directly on the phone. It uses **TenSeiNet**, a compact 2x upscaling model trained for this project and executed locally with ONNX Runtime. Small images can be enhanced up to 4x, while output size and colour correction are selected automatically for each photo.

The interface is built around a single workflow: choose a photo, tap **Enhance**, compare the result, and save or share it.

<div align="center">
  <img src="Images/demo.svg" alt="Animated before and after comparison" width="520"><br>
  <sub>Real TenSeiNet 2x output on a public domain portrait</sub>
</div>

## Features

<table>
<tr>
<td width="50%" valign="top">

### Enhance
TenSeiNet upscaling<br>
Up to 4x for small pictures<br>
Automatic output size<br>
Fully offline processing

</td>
<td width="50%" valign="top">

### Color
Automatic exposure<br>
Contrast and white balance<br>
Natural vibrance<br>
No sliders to adjust

</td>
</tr>
<tr>
<td valign="top">

### Compare
Before and after slider<br>
Pinch and double-tap zoom<br>
Full screen view<br>
Live progress with cancel

</td>
<td valign="top">

### Keep
Save as JPG or PNG<br>
Optional auto-save<br>
Share and history<br>
In-app updates

</td>
</tr>
</table>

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

## How It Works

1. Select a JPG, PNG or WebP image from the gallery.
2. TenSei Upscale analyses the image and chooses the output size and colour correction automatically.
3. TenSeiNet performs the upscaling on the device through ONNX Runtime.
4. Compare the original and enhanced versions with the slider and zoom controls.
5. Save the result to the gallery or share it with another app.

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

## Support

If TenSei Upscale is useful to you, you can support its development through UPI.

<div align="center">

<a href="https://koustubh12345.github.io/TenSei-Upscale-image/pay.html"><img src="https://img.shields.io/badge/Pay%20with-Google%20Pay-4285F4?style=for-the-badge&logo=googlepay&logoColor=white" alt="Pay with Google Pay" height="44"></a>

<br><br>

<img src="Images/upi-qr.png" alt="UPI QR code" width="220"><br>
<sub>Scan with Google Pay or any UPI app</sub>

</div>

```text
koustubhgaikwad7-1@okaxis
```

Starring the repository also helps.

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
