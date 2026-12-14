<div align="center">

<img src="docs/icon.svg" width="112" alt="Search By Image icon">

# Search By Image

**One image. Seven search engines. One app.**

<p>
  <a href="https://github.com/BlazeFTL/Search-By-Image/releases"><img src="https://img.shields.io/github/downloads/BlazeFTL/Search-By-Image/total?style=for-the-badge&logo=github&label=Downloads&color=6750A4" alt="Downloads"></a>
  <a href="https://github.com/BlazeFTL/Search-By-Image/releases/latest"><img src="https://img.shields.io/github/v/release/BlazeFTL/Search-By-Image?style=for-the-badge&logo=github&label=Release&color=E5534B" alt="Release"></a>
  <a href="https://github.com/BlazeFTL/Search-By-Image/stargazers"><img src="https://img.shields.io/github/stars/BlazeFTL/Search-By-Image?style=for-the-badge&logo=github&label=Stars&color=F59E0B" alt="Stars"></a>
  <a href="https://github.com/BlazeFTL/Search-By-Image/actions/workflows/build.yml"><img src="https://img.shields.io/github/actions/workflow/status/BlazeFTL/Search-By-Image/build.yml?style=for-the-badge&logo=githubactions&logoColor=white&label=Build" alt="Build"></a>
</p>

<p>
  <img src="https://img.shields.io/badge/Android-9%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 9+">
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/Material%203-Expressive-7C3AED?style=for-the-badge&logo=materialdesign&logoColor=white" alt="Material 3 Expressive">
</p>

<p>
  <a href="https://github.com/BlazeFTL/Search-By-Image/releases/latest"><img src="https://img.shields.io/badge/APK-Download%20latest-6750A4?style=for-the-badge&logo=android&logoColor=white&labelColor=555555" alt="Download latest APK" height="48"></a>
</p>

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

Download the APK from [Releases](https://github.com/BlazeFTL/Search-By-Image/releases/latest) and install it.

## Build

Open [Actions → Build APK](https://github.com/BlazeFTL/Search-By-Image/actions/workflows/build.yml), tap **Run workflow** and choose:

| Option | Effect |
| --- | --- |
| Make a release | Publishes the APK with an automatic changelog |
| Bump version | V1.0.0 → V1.0.1 … V1.0.9 → V1.1.0 |
| Reduce APK size | R8, resource/image optimization, compression |

Every push also builds an APK. All builds are signed with the key in `app/release.p12`.

To build locally (JDK 21, Android SDK, Gradle 9.6.0):

```sh
gradle :app:assembleRelease
```

## Privacy

The app has no server of its own. Your image goes straight to the engines whose tabs load: your first engine, preloaded tabs and any tab you open. Google Lens, Yandex and Lenso.ai are preloaded by default. Each engine’s privacy policy applies.

## Troubleshooting

Long-press the engine name on the results screen to copy its log.

## Credits

Yandex, Bing, TinEye and AI chat upload flows are adapted from [AKS-Labs/CircleToSearch](https://github.com/AKS-Labs/CircleToSearch) (GPL-3.0).
