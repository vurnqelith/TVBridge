# TVBridge (`com.tvbridge.launcher`)

**TVBridge** is a production-ready Android TV compatibility launcher and runtime bridge built in Kotlin & Jetpack Compose for TV. It lets you **discover, sideload, orient, and control standard Android mobile (phone/tablet) apps** on any **Android TV or Google TV** device (**Android 8.0 Oreo / API 26 through Android 14+ / API 34+**).

## Download APK

- **Latest Release (direct `.apk` download):** [TVBridge Releases](https://github.com/vurnqelith/TVBridge/releases/latest)
- **CI Build Artifacts:** [GitHub Actions](https://github.com/vurnqelith/TVBridge/actions)

---

## Key Features

### 1. Universal App Drawer & Auto-Banner Synthesizer
- Discovers both **TV-Native** (`CATEGORY_LEANBACK_LAUNCHER`) and **Mobile Sideloaded** (`CATEGORY_LAUNCHER`) apps using `QUERY_ALL_PACKAGES` while filtering out headless OEM daemons.
- **Auto-Banner Synthesizer (`BannerGenerator.kt`)**: Extracts the dominant color palette from any mobile app's icon via AndroidX Palette KTX and renders a crisp, cached **320×180** TV banner with centered icon and title so every phone app looks native on a 10-foot TV screen.
- Filter tabs (**All Apps**, **Mobile Apps**, **TV Apps**, **Favorites**), instant search, and glowing D-Pad focus cards.

### 2. Wireless Wi-Fi & Local/USB APK Sideloader
- **Built-in HTTP Upload Server (`WirelessApkServer.kt`)**: Starts a lightweight `ServerSocket` server on port **`8899`** with an embedded dark upload web UI and an on-screen **ZXing QR code**. Upload `.apk` files straight from your phone or PC browser over local Wi-Fi — streamed directly to disk for low-RAM TV boxes.
- **Modern `PackageInstaller.Session` Sideloader (`ApkInstallerManager.kt`)**: Compatible with Android 8–14 scoped storage, SAF document picker, Downloads folder, and mounted USB OTG drives.

### 3. Orientation & OLED-Black Pillarbox Engine
- **`OrientationOverlayService.kt`**: Android 14-safe `specialUse` foreground service managing a non-focusable, non-touchable `TYPE_APPLICATION_OVERLAY` window.
- Supported per-app & global modes:
  - **Force Landscape** (`SCREEN_ORIENTATION_LANDSCAPE`)
  - **Sensor Landscape** (`SCREEN_ORIENTATION_SENSOR_LANDSCAPE`)
  - **Smart Portrait Pillarbox** — Centers portrait apps inside a crisp **9:16** or **10:16** vertical frame flanked by pure OLED-black (`#000000`) pillarboxes so mobile UIs never stretch horizontally.
  - **App Default** (`SCREEN_ORIENTATION_UNSPECIFIED`)

### 4. Virtual Mouse, D-Pad Key Interceptor & Gesture Engine
- **`TVMouseAccessibilityService.kt`**: Uses `FLAG_REQUEST_FILTER_KEY_EVENTS` and `TYPE_ACCESSIBILITY_OVERLAY`.
- **Standard D-Pad Mode**: Passes every remote key through untouched.
- **Virtual Mouse Mode** (toggle via **Double-Tap Back ≤ 400ms** or **Long-Press Play/Pause 500ms**, configurable):
  - Hardware-accelerated neon-ring cursor (**Small / Medium / Large**) with 6-second auto-hide.
  - Smooth physics-based acceleration when holding D-Pad; **4px precision nudge** on single tap.
  - **OK / D-Pad Center (Short Press)**: Real touch tap (`GestureDescription`).
  - **OK / D-Pad Center (Long Press, 600ms)**: Touch long-press for drag-and-drop & context menus.
  - **Hold Menu/Info + D-Pad** (or **Edge Auto-Scroll**): Smooth **350ms** multi-point swipe scrolling.
  - **Fast-Forward / Rewind** (or **Menu + Ch+/Ch-**): Two-finger diverging/converging **Pinch-to-Zoom** gestures.

### 5. Per-App Profiles & Guided TV Permission Wizard
- **Long-press OK** on any app tile to configure Orientation Mode, Pillarbox Ratio, Auto-Activate Virtual Mouse, Cursor Speed (**1.0x–3.0x**), Pointer Size, Favorite pin, App Info, Force Stop, and Uninstall — persisted via **Jetpack Preferences DataStore**.
- **Permission Wizard**: Auto-detects missing Overlay, Accessibility, and Unknown App Install permissions, provides one-click Settings intents, and shows copy-ready ADB commands for restricted Android TVs (Xiaomi Mi Box, Fire TV, Google TV, Sony, TCL).

---

## Tech Stack
- **Language:** Kotlin 1.9.24 + Coroutines & StateFlow
- **Build System:** Gradle 8.8 Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`), AGP 8.4.2
- **Targets:** `minSdk = 26` (Android 8.0) • `compileSdk = 34` • `targetSdk = 34` (Android 14)
- **UI:** Jetpack Compose for TV (`androidx.tv:tv-foundation`, `androidx.tv:tv-material`) + hardware-accelerated Android View overlays
- **Storage:** Jetpack Preferences DataStore
- **Libraries:** AndroidX Palette KTX, ZXing Core

---

## Building from Source

```bash
# 1. Clone the repository
git clone https://github.com/vurnqelith/TVBridge.git
cd TVBridge

# 2. Build the debug APK
./gradlew assembleDebug
```

The APK will be generated at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

Open directly in **Android Studio Iguana / Jellyfish / Koala+** — Gradle sync works out of the box.

---

## Installing & Granting Permissions via ADB

Some Android TV devices (Xiaomi Mi Box, Sony, TCL, Chromecast with Google TV, Fire TV) hide the Overlay or Accessibility toggles inside Settings. Enable **Developer Options → USB Debugging** on your TV and run:

```bash
# Install TVBridge
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Grant Overlay permission (Orientation lock + OLED pillarboxes)
adb shell appops set com.tvbridge.launcher SYSTEM_ALERT_WINDOW allow

# Enable Virtual Mouse & Key Bridge AccessibilityService
adb shell settings put secure enabled_accessibility_services com.tvbridge.launcher/.service.TVMouseAccessibilityService
adb shell settings put secure accessibility_enabled 1

# (Optional) Allow built-in APK sideloader
adb shell appops set com.tvbridge.launcher REQUEST_INSTALL_PACKAGES allow
```

---

## Remote Control Cheat Sheet

| Remote Action | Standard D-Pad Mode | Virtual Mouse Mode |
| --- | --- | --- |
| **Double-Tap Back** (≤400ms) or **Hold Play/Pause** | Switch to Virtual Mouse Mode | Switch back to Standard D-Pad Mode |
| **D-Pad Tap** | Normal navigation | Precision **4px** cursor nudge |
| **D-Pad Hold** | Normal repeat | Smooth accelerated cursor glide |
| **OK (Short Press)** | Select / Launch | Real touch tap at cursor tip |
| **OK (Hold 600ms)** | Per-app config (in TVBridge) | **600ms** touch long-press |
| **Hold Menu/Info + D-Pad** | Pass-through | **350ms** swipe scroll |
| **Fast-Forward / Rewind** (or **Menu + Ch+/Ch-**) | Pass-through | Two-finger **Pinch-to-Zoom** |

---

## License
Released under the [MIT License](LICENSE).
