# TVBridge — Live Project State Checklist

Last Updated: Phase 1 Initialization

## Phase 1: Project Setup, Manifest & Android 8–14 Compatibility Foundation
- [x] `PLAN.md`
- [x] `PROJECT_STATE.md`
- [x] `settings.gradle.kts`
- [x] `build.gradle.kts`
- [x] `gradle.properties`
- [x] `gradle/libs.versions.toml`
- [x] `gradle/wrapper/gradle-wrapper.properties` (+ wrapper scripts)
- [x] `app/build.gradle.kts`
- [x] `app/proguard-rules.pro`
- [x] `app/src/main/AndroidManifest.xml` (features, permissions, specialUse FGS property, dual launcher, FileProvider, services, receivers)
- [x] `app/src/main/res/xml/accessibility_service_config.xml`
- [x] `app/src/main/res/xml/file_paths.xml`
- [x] `app/src/main/res/values/strings.xml`, `colors.xml`, `themes.xml`
- [x] `app/src/main/res/drawable/` (`app_banner.xml`, `ic_launcher_background.xml`, `ic_launcher_foreground.xml`)
- [x] `app/src/main/res/mipmap-anydpi-v26/` (`ic_launcher.xml`, `ic_launcher_round.xml`)

## Phase 2: Universal App Drawer, Banner Generator & Wireless/Local APK Sideloader
- [x] `data/Models.kt` (AppInfo, AppCategory, OrientationMode, CursorSize, AppProfile, GlobalSettings, TransferState, etc.)
- [x] `data/PreferencesRepository.kt` (Jetpack DataStore persistence for global settings & per-app profiles)
- [x] `media/BannerGenerator.kt` (Palette KTX dominant color extraction + crisp 320x180 TV banner synthesis + disk/memory cache)
- [x] `data/AppRepository.kt` (PackageManager query for LAUNCHER/LEANBACK_LAUNCHER, system daemon filtering, TV_NATIVE/MOBILE_SIDELOADED tagging, FAVORITE integration, launch/uninstall/info/force-stop helpers)
- [x] `installer/ApkInstallReceiver.kt` (PackageInstaller callback receiver handling user-confirmation Intent & status updates)
- [x] `installer/ApkInstallerManager.kt` (PackageInstaller.Session API streaming from Content URI, File, or USB OTG)
- [x] `installer/QrCodeGenerator.kt` (ZXing QR code Bitmap generator)
- [x] `installer/WirelessApkServer.kt` (ServerSocket HTTP server on port 8899 with multipart upload parsing, embedded dark TV-styled HTML upload UI, progress & received APKs queue)
- [x] `util/NetworkUtils.kt` (LAN IPv4 detection for Wi-Fi/Ethernet)
- [x] `receiver/PackageChangeReceiver.kt` (Auto-refresh drawer on app install/uninstall/update)

## Phase 3: Global & Per-App Orientation & Aspect-Ratio Engine
- [x] `bridge/BridgeStateHolder.kt` (Shared StateFlow state across Activity, OrientationOverlayService, and TVMouseAccessibilityService)
- [x] `service/OrientationOverlayService.kt` (Foreground service with specialUse type, 0dp x 0dp overlay overriding `screenOrientation`, FORCE_LANDSCAPE, SENSOR_LANDSCAPE, SMART_PORTRAIT_PILLARBOX with OLED-black 9:16/10:16 bars, APP_DEFAULT, notification with Stop action)
- [x] App launch monitor applying saved orientation and virtual mouse profile immediately upon launch from TVBridge (and restoring defaults on return to TVBridge)

## Phase 4: Virtual Mouse, D-Pad Key Interceptor & Touch Gesture Engine
- [x] `ui/components/CursorOverlayView.kt` (Hardware-accelerated Canvas pointer with Small/Medium/Large sizes, high-contrast neon ring, click ripple animation, scroll/zoom mode badge, 6s auto-hide)
- [x] `service/TVMouseAccessibilityService.kt` (FLAG_REQUEST_FILTER_KEY_EVENTS, D-Pad pass-through in Standard Mode, Long-Press Play/Pause & Double-Tap Back ≤400ms hotkey toggle with toast badge, physics-based velocity acceleration + 4px fine tap nudge, GestureDescription tap, 600ms long-press, 350ms swipe/scroll via Menu/Info+D-Pad or edge auto-scroll, pinch-to-zoom two-finger StrokeDescription shortcut)

## Phase 5: TV-Optimized UI, Per-App Settings & TV Permission Wizard
- [x] `TVBridgeApp.kt` (Application class initializing notification channels and singletons)
- [x] `util/PermissionUtils.kt` (Overlay & Accessibility checks, intent builders, exact ADB commands)
- [x] `ui/theme/TVBridgeTheme.kt` (Dark 10-foot TV palette, glowing accent tokens, typography)
- [x] `ui/TVBridgeViewModel.kt` (Reactive StateFlow hub, search, filter tabs, launch orchestrator, server control, APK install trigger)
- [x] `ui/components/TopBar.kt` (Search, All/Mobile/TV/Favorites tabs, Wi-Fi APK Transfer button, Local APK button, Settings button, Permission Status badge)
- [x] `ui/components/AppCard.kt` (Focus scale animation, glowing border, TV/Mobile/Favorite badges, D-Pad Center launch, Long-Press config menu)
- [x] `ui/screens/HomeScreen.kt` (Responsive TV grid with `TvLazyVerticalGrid` / focus management, empty states, status banners)
- [x] `ui/screens/AppConfigDialog.kt` (Orientation mode, PillarBox ratio 9:16/10:16, Auto-Mouse ON/OFF, Cursor Speed 1x–3x, Pointer Size, Favorite toggle, App Info, Force Stop, Uninstall)
- [x] `ui/screens/PermissionWizardScreen.kt` (Auto-detects missing Overlay & Accessibility permissions, one-click settings intents, copy-ready ADB commands for restricted Android TVs)
- [x] `ui/screens/WirelessTransferDialog.kt` (Starts/stops port 8899 server, displays QR code + URL + live upload status + one-click Install button)
- [x] `ui/screens/LocalApkPickerDialog.kt` (SAF file picker + USB/Downloads APK scanner)
- [x] `ui/screens/SettingsDialog.kt` (Global default orientation, hotkey mode, cursor speed/size, edge auto-scroll, auto-hide timeout)
- [x] `MainActivity.kt` (Single-activity Compose host with D-Pad focus handling, permission wizard trigger, install intent handling)

## Phase 6: Final Build Audit & Setup Documentation
- [x] Full Gradle build verification (`./gradlew assembleDebug` — `BUILD SUCCESSFUL`!)
- [x] Fixed all compile errors (`StateFlow.distinctUntilChanged`, `Border(shape = ...)`)
- [x] `README.md` with build, sideload, ADB permission commands, remote hotkey cheat sheet, and troubleshooting guide
- [x] GitHub essentials (`.gitignore`, MIT `LICENSE`, `.github/workflows/android-build.yml`)
- [x] Final audit confirming zero TODOs, stubs, or placeholders

## Technical Constraints Tracker
- Kotlin 1.9+, Coroutines & StateFlow
- Gradle Kotlin DSL + `gradle/libs.versions.toml`
- `compileSdk = 34`, `minSdk = 26`, `targetSdk = 34`
- Jetpack Compose for TV (`androidx.tv:tv-foundation`, `androidx.tv:tv-material`)
- Preferences DataStore
- `QUERY_ALL_PACKAGES`, `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `REQUEST_INSTALL_PACKAGES`, `INTERNET`, `ACCESS_WIFI_STATE`
- `PROPERTY_SPECIAL_USE_FGS_SUBTYPE = "orientation_and_input_bridge"`
- `accessibility_service_config.xml`: `canPerformGestures="true"`, `canRequestFilterKeyEvents="true"`, `accessibilityFlags="flagRequestFilterKeyEvents|flagRetrieveInteractiveWindows"`, `accessibilityFeedbackType="feedbackGeneric"`
