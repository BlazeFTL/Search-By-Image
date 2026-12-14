<div align="center">

<img src="docs/icon.svg" width="112" alt="Search By Image icon">

# Search By Image

**One image. Seven search engines. One app.**

[![Build](https://github.com/BlazeFTL/Search-By-Image/actions/workflows/build.yml/badge.svg)](https://github.com/BlazeFTL/Search-By-Image/actions/workflows/build.yml)
![Android 9+](https://img.shields.io/badge/Android-9%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Material 3 Expressive](https://img.shields.io/badge/Material%203-Expressive-7C3AED?logo=materialdesign&logoColor=white)

<br>

<img src="docs/screenshots/home.png" width="30%" alt="Home screen with add menu">
<img src="docs/screenshots/edit.png" width="30%" alt="Image editing tools">
<img src="docs/screenshots/results.png" width="30%" alt="Search results">

<img src="docs/screenshots/settings.png" width="30%" alt="Appearance and add menu settings">
<img src="docs/screenshots/settings-more.png" width="30%" alt="Engine, prompt and preload settings">

</div>

## Features

- **Seven engines in tabs:** Google Lens, Yandex, Lenso.ai, Bing, TinEye, Duck.ai and Brave AI.
- **Add images your way:** camera, gallery, files, image link, or **Share** from another app.
- **Edit before searching:** crop, rotate, flip and auto enhance.
- **Quick switching:** preload selected tabs, with adjustable delay.
- **Custom AI prompt:** choose what Duck.ai and Brave AI are asked.
- **Personal look:** 12 solid and 8 mixed accents, optional tinted background.
- **Safe by default:** SafeSearch stays on where supported until you confirm you are 18+.
- **Easy export:** copy, share or open any result in your browser.

## Install

1. Open [Actions](https://github.com/BlazeFTL/Search-By-Image/actions/workflows/build.yml) while signed in to GitHub.
2. Open the latest successful run and download the **SearchByImage** artifact.
3. Unzip it and install the APK.

## Build

Requires JDK 21, Android SDK and Gradle 9.6.0.

```sh
gradle :app:assembleRelease
```

Every push builds an APK with GitHub Actions. To sign with your own key, add these repository secrets:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | Keystore file, Base64 encoded |
| `KEYSTORE_PASSWORD` | Keystore and key password |
| `KEY_ALIAS` | Key alias |

Without them, the APK is signed with a debug key.

## Privacy

The app has no server of its own. Your image goes straight to the engines whose tabs load: your first engine, preloaded tabs and any tab you open. Google Lens, Yandex and Lenso.ai are preloaded by default. Each engine’s privacy policy applies.

## Troubleshooting

Long-press the engine name on the results screen to copy its log.

## Credits

Yandex, Bing, TinEye and AI chat upload flows are adapted from [AKS-Labs/CircleToSearch](https://github.com/AKS-Labs/CircleToSearch) (GPL-3.0).
