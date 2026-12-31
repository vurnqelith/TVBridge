package com.tvbridge.launcher.data

import android.graphics.Bitmap

enum class AppCategory(val label: String) {
    TV_NATIVE("TV Native"),
    MOBILE_SIDELOADED("Mobile")
}

enum class AppFilterTab(val label: String) {
    ALL("All Apps"),
    MOBILE("Mobile Apps"),
    TV("TV Apps"),
    FAVORITES("Favorites")
}

enum class OrientationMode(val label: String, val shortLabel: String, val description: String) {
    FORCE_LANDSCAPE(
        label = "Force Landscape",
        shortLabel = "Landscape",
        description = "Locks portrait-only phone apps into full 16:9 landscape."
    ),
    SENSOR_LANDSCAPE(
        label = "Sensor Landscape",
        shortLabel = "Sensor",
        description = "Allows either standard or reverse landscape orientation."
    ),
    SMART_PORTRAIT_PILLARBOX(
        label = "Smart Portrait Pillarbox",
        shortLabel = "Pillarbox",
        description = "Centers portrait apps in a sharp vertical frame with OLED-black side bars."
    ),
    APP_DEFAULT(
        label = "App Default",
        shortLabel = "Default",
        description = "Leaves orientation control entirely to the target app."
    )
}

enum class PillarboxRatio(val label: String, val aspectWidth: Float, val aspectHeight: Float) {
    RATIO_9_16("9:16 Phone", 9f, 16f),
    RATIO_10_16("10:16 Tablet", 10f, 16f)
}

enum class CursorSize(val label: String, val scaleFactor: Float) {
    SMALL("Small", 0.78f),
    MEDIUM("Medium", 1.0f),
    LARGE("Large", 1.38f)
}

enum class ToggleHotkey(val label: String, val description: String) {
    DOUBLE_BACK("Double-Tap Back (400ms)", "Quickly tap Back twice to toggle Virtual Mouse Mode."),
    LONG_PLAY_PAUSE("Long-Press Play/Pause", "Hold the remote Play/Pause button for 500ms."),
    BOTH("Both Shortcuts", "Allows either Double-Tap Back or Long-Press Play/Pause.")
}

data class AppProfile(
    val packageName: String,
    val orientationMode: OrientationMode = OrientationMode.FORCE_LANDSCAPE,
    val pillarboxRatio: PillarboxRatio = PillarboxRatio.RATIO_9_16,
    val autoActivateMouse: Boolean = false,
    val cursorSpeedMultiplier: Float = 1.5f,
    val cursorSize: CursorSize = CursorSize.MEDIUM,
    val isFavorite: Boolean = false
)

data class GlobalSettings(
    val defaultOrientationMode: OrientationMode = OrientationMode.APP_DEFAULT,
    val defaultPillarboxRatio: PillarboxRatio = PillarboxRatio.RATIO_9_16,
    val defaultCursorSpeed: Float = 1.5f,
    val defaultCursorSize: CursorSize = CursorSize.MEDIUM,
    val toggleHotkey: ToggleHotkey = ToggleHotkey.BOTH,
    val autoHideSeconds: Int = 6,
    val edgeAutoScroll: Boolean = true,
    val showAppLabels: Boolean = true
)

data class AppEntry(
    val packageName: String,
    val label: String,
    val versionName: String,
    val category: AppCategory,
    val isSystemApp: Boolean,
    val hasLeanbackBanner: Boolean,
    val bannerBitmap: Bitmap?,
    val profile: AppProfile
) {
    val isFavorite: Boolean get() = profile.isFavorite
}

data class ReceivedApk(
    val id: String,
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val receivedAtMillis: Long,
    val appLabel: String? = null,
    val packageName: String? = null,
    val versionName: String? = null
)

sealed class InstallStatus {
    data object Idle : InstallStatus()
    data class Installing(val fileName: String, val message: String = "Preparing installation…") : InstallStatus()
    data class PendingUserAction(val fileName: String) : InstallStatus()
    data class Success(val fileName: String, val packageName: String?) : InstallStatus()
    data class Error(val fileName: String, val message: String) : InstallStatus()
}

data class ServerState(
    val isRunning: Boolean = false,
    val port: Int = 8899,
    val serverUrl: String? = null,
    val qrBitmap: Bitmap? = null,
    val receivedApks: List<ReceivedApk> = emptyList(),
    val statusMessage: String = "Server stopped",
    val errorMessage: String? = null,
    val activeUploadName: String? = null
)

data class PermissionStatus(
    val hasOverlayPermission: Boolean,
    val hasAccessibilityPermission: Boolean,
    val canRequestInstalls: Boolean
) {
    val allCoreGranted: Boolean get() = hasOverlayPermission && hasAccessibilityPermission
}

data class BridgeRuntimeState(
    val activePackageName: String? = null,
    val activeAppLabel: String? = null,
    val orientationMode: OrientationMode = OrientationMode.APP_DEFAULT,
    val pillarboxRatio: PillarboxRatio = PillarboxRatio.RATIO_9_16,
    val isVirtualMouseActive: Boolean = false,
    val isScrollModeActive: Boolean = false,
    val cursorSpeedMultiplier: Float = 1.5f,
    val cursorSize: CursorSize = CursorSize.MEDIUM,
    val autoHideSeconds: Int = 6,
    val edgeAutoScroll: Boolean = true,
    val toggleHotkey: ToggleHotkey = ToggleHotkey.BOTH,
    val isOrientationServiceRunning: Boolean = false,
    val isAccessibilityServiceConnected: Boolean = false
)
