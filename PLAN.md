# TVBridge (`com.tvbridge.launcher`) — Architectural Blueprint

## 1. Vision & Scope
**TVBridge** is a production-ready Android TV compatibility launcher and runtime bridge written in Kotlin (API 26–34) that lets users discover, sideload, orient, and control standard Android mobile (phone/tablet) applications on any Android TV or Google TV device using only a standard D-Pad remote.

## 2. Technical Stack
- **Language:** Kotlin 1.9.24 + Coroutines 1.8.1 + StateFlow
- **Build System:** Gradle 8.8 (Kotlin DSL), Version Catalog (`gradle/libs.versions.toml`), AGP 8.4.2
- **SDK Targets:** `compileSdk = 34`, `minSdk = 26` (Android 8.0 Oreo), `targetSdk = 34` (Android 14)
- **UI Framework:** Jetpack Compose for TV (`androidx.tv:tv-foundation`, `androidx.tv:tv-material`) + Hardware-accelerated `WindowManager` / `AccessibilityOverlay` Views for cursor and orientation enforcement
- **Persistence:** Jetpack Preferences DataStore (`com.tvbridge.launcher.data.PreferencesRepository`)
- **Utilities:** AndroidX Palette KTX (dominant color extraction for banners), ZXing Core (QR code synthesis for wireless APK upload)

## 3. Directory Structure
```text
/home/antigravity
├── PLAN.md
├── PROJECT_STATE.md
├── README.md
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
│       └── gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/
        │   ├── drawable/
        │   │   ├── app_banner.xml
        │   │   ├── ic_launcher_background.xml
        │   │   └── ic_launcher_foreground.xml
        │   ├── mipmap-anydpi-v26/
        │   │   ├── ic_launcher.xml
        │   │   └── ic_launcher_round.xml
        │   ├── values/
        │   │   ├── strings.xml
        │   │   ├── colors.xml
        │   │   └── themes.xml
        │   └── xml/
        │       ├── accessibility_service_config.xml
        │       └── file_paths.xml
        └── java/com/tvbridge/launcher/
            ├── TVBridgeApp.kt
            ├── MainActivity.kt
            ├── data/
            │   ├── Models.kt
            │   ├── PreferencesRepository.kt
            │   └── AppRepository.kt
            ├── media/
            │   └── BannerGenerator.kt
            ├── installer/
            │   ├── ApkInstallerManager.kt
            │   ├── ApkInstallReceiver.kt
            │   ├── WirelessApkServer.kt
            │   └── QrCodeGenerator.kt
            ├── bridge/
            │   └── BridgeStateHolder.kt
            ├── service/
            │   ├── OrientationOverlayService.kt
            │   └── TVMouseAccessibilityService.kt
            ├── receiver/
            │   └── PackageChangeReceiver.kt
            ├── util/
            │   ├── PermissionUtils.kt
            │   └── NetworkUtils.kt
            └── ui/
                ├── theme/
                │   └── TVBridgeTheme.kt
                ├── TVBridgeViewModel.kt
                ├── screens/
                │   ├── HomeScreen.kt
                │   ├── PermissionWizardScreen.kt
                │   ├── WirelessTransferDialog.kt
                │   ├── LocalApkPickerDialog.kt
                │   ├── SettingsDialog.kt
                │   └── AppConfigDialog.kt
                └── components/
                    ├── AppCard.kt
                    ├── TopBar.kt
                    └── CursorOverlayView.kt
```

## 4. Dependency Graph & Runtime Architecture
```text
MainActivity (Compose for TV UI)
  └── TVBridgeViewModel
        ├── AppRepository ──► PackageManager + BannerGenerator (Palette KTX)
        ├── PreferencesRepository ──► Jetpack DataStore (Global & Per-App Profiles)
        ├── ApkInstallerManager ──► PackageInstaller.Session + ApkInstallReceiver
        ├── WirelessApkServer ──► ServerSocket(:8899) + QrCodeGenerator (ZXing)
        ├── PermissionUtils ──► Settings.canDrawOverlays / AccessibilityManager
        └── App Launch Pipeline
              ├── Updates BridgeStateHolder (active package + profile)
              ├── Starts/Updates OrientationOverlayService (TYPE_APPLICATION_OVERLAY)
              │     ├── FORCE_LANDSCAPE (SCREEN_ORIENTATION_LANDSCAPE)
              │     ├── SENSOR_LANDSCAPE (SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
              │     ├── SMART_PORTRAIT_PILLARBOX (Centered 9:16/10:16 frame + OLED-black bars)
              │     └── APP_DEFAULT (SCREEN_ORIENTATION_UNSPECIFIED)
              └── Configures TVMouseAccessibilityService (TYPE_ACCESSIBILITY_OVERLAY)
                    ├── Key Interception (FLAG_REQUEST_FILTER_KEY_EVENTS)
                    ├── Hotkey Toggle (Long-press Play/Pause OR Double-tap Back ≤400ms)
                    ├── Physics-based Cursor Acceleration + Auto-hide (6s)
                    └── GestureDescription Dispatch (Tap, 600ms Long-Press, 350ms Swipe, Pinch-Zoom)
```

## 5. Android 8–14 Compatibility Guarantees
1. **API 26–34 Overlay:** Uses `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY` across all supported versions (API 26+).
2. **Android 11+ Package Visibility:** Declares `QUERY_ALL_PACKAGES` plus explicit `<queries>` intents.
3. **Android 14+ Foreground Service:** Declares `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE = "orientation_and_input_bridge"`.
4. **Android 13/14 Broadcast Receivers:** Uses `Context.RECEIVER_NOT_EXPORTED` / `RECEIVER_EXPORTED` flags safely via SDK version checks and `PendingIntent.FLAG_MUTABLE` only where required by `PackageInstaller` status callbacks (`FLAG_MUTABLE` on API 31+ for `PackageInstaller.Session.commit`).
5. **Android 10–14 Scoped Storage APK Sideloading:** Uses `ContentResolver.openInputStream(uri)` streaming directly into `PackageInstaller.Session.openWrite(...)` and `FileProvider` for legacy paths.
6. **Hardware Optionality:** Marks `leanback`, `touchscreen`, `location.gps`, and `camera` as `required="false"`.
7. **Dual Launcher Discovery:** Declares both `CATEGORY_LAUNCHER` and `CATEGORY_LEANBACK_LAUNCHER` on `MainActivity`.
