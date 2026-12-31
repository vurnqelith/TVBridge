package com.tvbridge.launcher.bridge

import com.tvbridge.launcher.data.AppProfile
import com.tvbridge.launcher.data.BridgeRuntimeState
import com.tvbridge.launcher.data.CursorSize
import com.tvbridge.launcher.data.GlobalSettings
import com.tvbridge.launcher.data.OrientationMode
import com.tvbridge.launcher.data.PillarboxRatio
import com.tvbridge.launcher.data.ToggleHotkey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Process-wide reactive bridge coordinating TVBridge UI, OrientationOverlayService,
 * and TVMouseAccessibilityService.
 */
object BridgeStateHolder {

    private val _state = MutableStateFlow(BridgeRuntimeState())
    val state: StateFlow<BridgeRuntimeState> = _state.asStateFlow()

    fun applyGlobalSettings(settings: GlobalSettings) {
        _state.update { current ->
            current.copy(
                toggleHotkey = settings.toggleHotkey,
                autoHideSeconds = settings.autoHideSeconds,
                edgeAutoScroll = settings.edgeAutoScroll,
                cursorSpeedMultiplier = if (current.activePackageName == null) {
                    settings.defaultCursorSpeed
                } else {
                    current.cursorSpeedMultiplier
                },
                cursorSize = if (current.activePackageName == null) {
                    settings.defaultCursorSize
                } else {
                    current.cursorSize
                }
            )
        }
    }

    fun applyAppLaunchProfile(appLabel: String, profile: AppProfile, globalSettings: GlobalSettings) {
        _state.update { current ->
            current.copy(
                activePackageName = profile.packageName,
                activeAppLabel = appLabel,
                orientationMode = profile.orientationMode,
                pillarboxRatio = profile.pillarboxRatio,
                isVirtualMouseActive = profile.autoActivateMouse && current.isAccessibilityServiceConnected,
                isScrollModeActive = false,
                cursorSpeedMultiplier = profile.cursorSpeedMultiplier,
                cursorSize = profile.cursorSize,
                autoHideSeconds = globalSettings.autoHideSeconds,
                edgeAutoScroll = globalSettings.edgeAutoScroll,
                toggleHotkey = globalSettings.toggleHotkey
            )
        }
    }

    fun clearActiveApp(globalSettings: GlobalSettings) {
        _state.update { current ->
            current.copy(
                activePackageName = null,
                activeAppLabel = null,
                orientationMode = globalSettings.defaultOrientationMode,
                pillarboxRatio = globalSettings.defaultPillarboxRatio,
                isVirtualMouseActive = false,
                isScrollModeActive = false,
                cursorSpeedMultiplier = globalSettings.defaultCursorSpeed,
                cursorSize = globalSettings.defaultCursorSize
            )
        }
    }

    fun setOrientationMode(mode: OrientationMode, ratio: PillarboxRatio? = null) {
        _state.update { current ->
            current.copy(
                orientationMode = mode,
                pillarboxRatio = ratio ?: current.pillarboxRatio
            )
        }
    }

    fun setVirtualMouseActive(active: Boolean) {
        _state.update { current ->
            current.copy(
                isVirtualMouseActive = active,
                isScrollModeActive = if (!active) false else current.isScrollModeActive
            )
        }
    }

    fun setScrollModeActive(active: Boolean) {
        _state.update { current ->
            current.copy(isScrollModeActive = active)
        }
    }

    fun setCursorAppearance(speed: Float, size: CursorSize) {
        _state.update { current ->
            current.copy(
                cursorSpeedMultiplier = speed.coerceIn(1.0f, 3.0f),
                cursorSize = size
            )
        }
    }

    fun setOrientationServiceRunning(running: Boolean) {
        _state.update { it.copy(isOrientationServiceRunning = running) }
    }

    fun setAccessibilityServiceConnected(connected: Boolean) {
        _state.update { current ->
            current.copy(
                isAccessibilityServiceConnected = connected,
                isVirtualMouseActive = if (!connected) false else current.isVirtualMouseActive
            )
        }
    }

    fun setToggleHotkey(hotkey: ToggleHotkey) {
        _state.update { it.copy(toggleHotkey = hotkey) }
    }
}
