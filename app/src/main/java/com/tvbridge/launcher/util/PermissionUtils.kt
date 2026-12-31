package com.tvbridge.launcher.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import com.tvbridge.launcher.data.PermissionStatus
import com.tvbridge.launcher.service.TVMouseAccessibilityService

object PermissionUtils {

    const val ACCESSIBILITY_SERVICE_COMPONENT =
        "com.tvbridge.launcher/.service.TVMouseAccessibilityService"

    const val ADB_CMD_ENABLE_ACCESSIBILITY =
        "adb shell settings put secure enabled_accessibility_services com.tvbridge.launcher/.service.TVMouseAccessibilityService"

    const val ADB_CMD_ENABLE_ACCESSIBILITY_GLOBAL =
        "adb shell settings put secure accessibility_enabled 1"

    const val ADB_CMD_ALLOW_OVERLAY =
        "adb shell appops set com.tvbridge.launcher SYSTEM_ALERT_WINDOW allow"

    const val ADB_CMD_ALLOW_UNKNOWN_INSTALLS =
        "adb shell appops set com.tvbridge.launcher REQUEST_INSTALL_PACKAGES allow"

    fun checkPermissions(context: Context): PermissionStatus {
        val hasOverlay = Settings.canDrawOverlays(context)
        val hasAccessibility = isAccessibilityServiceEnabled(context) ||
            TVMouseAccessibilityService.isConnected
        val canInstall = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
        return PermissionStatus(
            hasOverlayPermission = hasOverlay,
            hasAccessibilityPermission = hasAccessibility,
            canRequestInstalls = canInstall
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(context, TVMouseAccessibilityService::class.java)
        val enabledServicesSetting = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServicesSetting)
        while (splitter.hasNext()) {
            val componentString = splitter.next()
            val enabledComponent = ComponentName.unflattenFromString(componentString)
            if (enabledComponent != null && enabledComponent == expectedComponent) {
                return true
            }
            if (componentString.equals(ACCESSIBILITY_SERVICE_COMPONENT, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun openOverlaySettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            openAppSettingsFallback(context)
        }
    }

    fun openAccessibilitySettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            openAppSettingsFallback(context)
        }
    }

    fun openUnknownInstallSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrElse {
                openAppSettingsFallback(context)
            }
        }
        return true
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun openAppSettingsFallback(context: Context): Boolean {
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }
}
