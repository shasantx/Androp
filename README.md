<p align="center">
  <img src="assets/banner.svg" alt="Androp — AirDrop-style local transfer for Android &amp; iPhone" width="100%" />
</p>

<p align="center">
  <a href="https://github.com/shasantx/Androp/releases/latest">
    <img src="https://img.shields.io/github/v/release/shasantx/Androp?style=for-the-badge&color=0A84FF&labelColor=0B0D12" alt="Latest Release" />
  </a>
  <a href="https://github.com/shasantx/Androp/actions">
    <img src="https://img.shields.io/github/actions/workflow/status/shasantx/Androp/release.yml?style=for-the-badge&label=Build&color=30D158&labelColor=0B0D12" alt="Build Status" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-2997FF?style=for-the-badge&labelColor=0B0D12" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/iPhone-Zero%20App%20Needed-0B2D5B?style=for-the-badge&labelColor=0B0D12" alt="Zero iPhone App" />
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-2C2C2E?style=for-the-badge&labelColor=0B0D12" alt="MIT License" />
  </a>
</p>

<p align="center">
  <strong>Send &amp; receive original-quality photos, 4K videos, and files between iPhone and Android at full local Wi-Fi speed — with zero app installed on the iPhone.</strong>
</p>

---

## Why Androp?

- **AirDrop-Inspired Obsidian UI** — Pure-black `#000000` canvas, `1px` hairlines, animated Apple AirDrop Blue (`#0A84FF`) concentric radar, and a Dynamic Island-style **Accept / Decline** incoming card complete with a real photo thumbnail preview.
- **Zero iPhone App Needed** — No App Store, no $99 Apple Developer fee, no 7-day sideload expiry. Just point the stock iPhone Camera at the QR code and Safari opens a matching obsidian dropzone.
- **Built for Maximum Local Speed**:
  - **512 KB buffered raw binary streaming** directly into Android's `MediaStore` (zero multipart overhead, zero RAM spikes even on multi-GB 4K videos).
  - **3x parallel upload pipeline** on multi-photo batches to saturate Wi-Fi bandwidth.
  - **Android Wi-Fi Low-Latency Lock + WakeLock** (`WIFI_MODE_FULL_LOW_LATENCY`) during active transfers to prevent radio power-saving throttling.
  - **Throttled UI progress updates** so Compose never competes with disk or network I/O.
- **100% Private & Offline** — Runs an embedded local server right on your Android phone. Nothing ever touches the internet or a cloud server.
- **Works Everywhere** — Works with **iPhone, iPad, Mac, Windows PC, Linux, and other Androids** — anything with a browser.

---

## Quick Start Tutorial

### 1. Install Androp on Android
1. Go to [**Releases**](https://github.com/shasantx/Androp/releases/latest) and download **`Androp-v1.0.1.apk`**.
2. Tap the downloaded APK on your Android phone and allow installing from your browser/files app.
3. Open **Androp**.

### 2. Connect Both Devices (Wi-Fi or Hotspot)
- **At home / office:** Connect both your Android and iPhone to the **same Wi-Fi network** (prefer **5 GHz** for fastest speeds).
- **Outdoors / no Wi-Fi:** Turn on your Android's **Mobile Hotspot** (set band to **5 GHz** in Hotspot settings if available) and connect the iPhone to it. *Mobile data can stay OFF — zero data is used.*

### 3. Receive Photos & Videos from iPhone
1. On Android, stay in **Receive from iPhone** mode — a **QR code** is shown automatically.
2. On iPhone, open the normal **Camera** app, point it at the QR code, and tap the Safari link banner.
3. Tap **Photos & Videos** (or **All Files**), pick as many items as you want, and hit **Send Now**.
4. The **Androp** card pops up on Android with a preview — tap **Accept**.
5. Files stream at full Wi-Fi speed directly into:
   - Photos → `Pictures/Androp` (visible immediately in your Gallery)
   - Videos → `Movies/Androp`
   - Other files → `Downloads/Androp`

### 4. Send Photos & Files from Android to iPhone
1. Switch to **Send to iPhone** (or share photos straight from your Android Gallery via the **Share Sheet → Androp**).
2. Pick **Photos** or **Any Files**.
3. Scan the QR code on iPhone (or tap the **From Android** tab in Safari) and tap **Save**.

---

## Tips for Maximum Transfer Speed (50–120+ MB/s)

| Tip | Why It Matters |
| :--- | :--- |
| **Use 5 GHz Wi-Fi or 5 GHz Hotspot** | 2.4 GHz tops out around 6–12 MB/s; 5 GHz hits 40–120+ MB/s locally. |
| **Keep phones close during large 4K videos** | Stronger signal keeps Wi-Fi at highest modulation rate (MCS). |
| **Send batches together** | Selecting multiple photos at once activates Androp's **3x parallel upload pipeline**. |

---

## How It Works Under the Hood

```mermaid
flowchart LR
    iOS["iPhone Safari<br/>(Zero-Install Web Portal)"] -- "1. POST /api/offer<br/>(metadata + thumbnail)" --> Android["Android AndropServer<br/>(Ktor CIO :8770)"]
    Android -- "2. Dynamic Island Card<br/>(Accept / Decline)" --> User["Android User"]
    User -- "3. Accept" --> Android
    iOS -- "4. 3x Parallel Raw Streams<br/>POST /api/upload/{id}" --> Android
    Android -- "5. 512 KB Buffered Sink<br/>+ Wi-Fi Low-Latency Lock" --> Store["Android MediaStore<br/>(Gallery / Downloads)"]
```

---

## Build from Source

### Prerequisites
- **JDK 21**
- **Android SDK** (API 36)

### Commands
```bash
# Run unit & end-to-end HTTP transfer tests (including parallel upload test)
./gradlew testDebugUnitTest

# Build signed release APK
./gradlew assembleRelease
```

The release APK is generated at:
```text
app/build/outputs/apk/release/app-release.apk
```

---

## License

Released under the [MIT License](LICENSE). Built by [@shasantx](https://github.com/shasantx).
