# RippleFiles-File Manager

RippleFiles is a beautifully designed, expressive file manager for Android, built with modern Kotlin and Jetpack Compose. It features a unique, customizable design language called "Skyline Ledger" that combines hard-edged geometric shapes with elegant typography and fluid micro-animations.

## Features
- **Local & Cloud Storage**: Seamlessly browse local files alongside Google Drive, Dropbox, and MEGA.
- **Skyline Ledger UI**: A brutalist yet playful aesthetic with customizable corner roundness, font styles, and amber accents.
- **Expressive Animations**: Rail slide tab indicators, icon lifts, and fluid layout transitions.
- **Built-in Tools**: Zip extraction, batch file renaming, predictive back navigation, and a robust document viewer for PDF and DOCX files.
- **Storage Cleaner**: A sleek, graphical breakdown of your storage with smart categorizations.

## Tech Stack
- Kotlin
- Jetpack Compose (Material 3)
- AndroidX Navigation & ViewModel
- Immutable Collections (`kotlinx.collections.immutable`)
- Apache POI (for DOCX parsing)

## Building
This project requires Android SDK 35 (or 36, depending on your setup) and JDK 17+.

## Downloads
[![Get it on Google Play](https://img.shields.io/badge/Get%20it%20on-Google%20Play-green?logo=google-play)](https://play.google.com/store/apps/details?id=com.ripple.filemanager)

## Screenshots
<p align="center">
  <img width="32%" alt="Screenshot_20261208-180117" src="https://github.com/user-attachments/assets/c28f2a0e-60fd-4c3b-b9ed-e071f6949e0f" />
  <img width="32%" alt="Screenshot_20261208-180121" src="https://github.com/user-attachments/assets/a53f4821-ea69-4e25-8f65-bdc5484c8846" />
  <img width="32%" alt="Screenshot_20261208-180127" src="https://github.com/user-attachments/assets/0463831f-749f-4520-b5ff-ec81e0a94da7" />
  <img width="32%" alt="Screenshot_20261208-180131" src="https://github.com/user-attachments/assets/a7ae61a9-3bad-4c5c-b59e-47393a4f8370" />
  <img width="32%" alt="Screenshot_20261208-180134" src="https://github.com/user-attachments/assets/8bc08e79-7d13-4f28-bef5-ea04df178918" />
  <img width="32%" alt="Screenshot_20261208-180138" src="https://github.com/user-attachments/assets/cadb0f28-0709-46c3-b4de-593a7600c8be" />
</p>

```bash
cd android
./gradlew assembleDebug
```
