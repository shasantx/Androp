# Androp

AirDrop-style local file, photo, and 4K video transfer between **iPhone** and **Android** — with **zero iPhone app required**.

## Features
- **Obsidian + Apple AirDrop Blue UI** — Pure-black `#000000` canvas, `1px` hairlines, animated concentric AirDrop radar, and a Dynamic Island-style **Accept / Decline** incoming transfer card with live photo previews.
- **Zero-Install iPhone Experience** — Scan the QR code with the stock iPhone Camera to open the matching Safari web portal.
- **Two-Way Local Transfers** — Send and receive full-resolution photos (HEIC/JPEG/PNG), 4K videos, and any files over local Wi-Fi or Android Mobile Hotspot. No internet, no cloud, no compression.
- **Direct Gallery & Downloads Saving** — Streams files directly into `Pictures/Androp`, `Movies/Androp`, and `Downloads/Androp` via Android `MediaStore`.
- **Android Share Sheet Support** — Share photos or files straight from Gallery/Files into Androp.

## Build & Test
```powershell
# Run unit & HTTP transfer integration tests
.\gradlew.bat testDebugUnitTest

# Build debug APK
.\gradlew.bat assembleDebug
```
The built APK will be at `app/build/outputs/apk/debug/app-debug.apk`.
