package com.tvbridge.launcher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.tvbridge.launcher.data.PermissionStatus
import com.tvbridge.launcher.ui.theme.TVColors
import com.tvbridge.launcher.util.PermissionUtils

@Composable
fun PermissionWizardScreen(
    permissionStatus: PermissionStatus,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var copiedLabel by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .clip(RoundedCornerShape(22.dp))
                .background(TVColors.BackgroundElevated)
                .border(1.5.dp, TVColors.Primary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .padding(26.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "TVBridge Permission Wizard",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TVColors.TextPrimary
                        )
                        Text(
                            text = "Grant Overlay & Accessibility so TVBridge can force landscape, add OLED pillarboxes, and drive a virtual mouse.",
                            fontSize = 13.sp,
                            color = TVColors.TextSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRefresh,
                            colors = ButtonDefaults.colors(containerColor = TVColors.Surface)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Re-Check")
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.colors(containerColor = TVColors.Surface)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // 1. Overlay Permission Card
                PermissionCard(
                    icon = Icons.Rounded.Layers,
                    title = "Display Over Other Apps (SYSTEM_ALERT_WINDOW)",
                    description = "Required for forced landscape lock and OLED-black 9:16 / 10:16 portrait pillarboxes.",
                    granted = permissionStatus.hasOverlayPermission,
                    actionLabel = "Open Overlay Settings",
                    adbCommand = PermissionUtils.ADB_CMD_ALLOW_OVERLAY,
                    copied = copiedLabel == "overlay",
                    onOpenSettings = { PermissionUtils.openOverlaySettings(context) },
                    onCopyAdb = {
                        PermissionUtils.copyToClipboard(context, "TVBridge Overlay ADB", PermissionUtils.ADB_CMD_ALLOW_OVERLAY)
                        copiedLabel = "overlay"
                    }
                )

                // 2. Accessibility Service Card
                PermissionCard(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "Virtual Mouse & Key Bridge (AccessibilityService)",
                    description = "Required to intercept D-Pad keys, render the neon cursor, and dispatch taps, swipes, and pinch-to-zoom gestures.",
                    granted = permissionStatus.hasAccessibilityPermission,
                    actionLabel = "Open Accessibility Settings",
                    adbCommand = PermissionUtils.ADB_CMD_ENABLE_ACCESSIBILITY,
                    copied = copiedLabel == "accessibility",
                    onOpenSettings = { PermissionUtils.openAccessibilitySettings(context) },
                    onCopyAdb = {
                        PermissionUtils.copyToClipboard(
                            context,
                            "TVBridge Accessibility ADB",
                            "${PermissionUtils.ADB_CMD_ENABLE_ACCESSIBILITY} && ${PermissionUtils.ADB_CMD_ENABLE_ACCESSIBILITY_GLOBAL}"
                        )
                        copiedLabel = "accessibility"
                    }
                )

                // 3. Unknown Sources Card (for built-in APK sideloader)
                PermissionCard(
                    icon = Icons.Rounded.Download,
                    title = "Install Unknown Apps (REQUEST_INSTALL_PACKAGES)",
                    description = "Optional: needed only for installing APKs sent via Wi-Fi Transfer or USB OTG.",
                    granted = permissionStatus.canRequestInstalls,
                    actionLabel = "Allow APK Installs",
                    adbCommand = PermissionUtils.ADB_CMD_ALLOW_UNKNOWN_INSTALLS,
                    copied = copiedLabel == "install",
                    onOpenSettings = { PermissionUtils.openUnknownInstallSettings(context) },
                    onCopyAdb = {
                        PermissionUtils.copyToClipboard(context, "TVBridge Install ADB", PermissionUtils.ADB_CMD_ALLOW_UNKNOWN_INSTALLS)
                        copiedLabel = "install"
                    }
                )

                // Helpful tip for Xiaomi / Fire TV / Google TV / Sony / TCL
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(TVColors.Surface)
                        .border(1.dp, TVColors.SurfaceBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = TVColors.AccentAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Hidden toggle on Xiaomi Mi Box, Fire TV, Sony, TCL, or Google TV? Enable Developer Options → USB Debugging, then run the copy-ready ADB commands above from your PC or phone (LADB/Bugjaeger).",
                        fontSize = 12.sp,
                        color = TVColors.TextSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.colors(
                            containerColor = if (permissionStatus.allCoreGranted) TVColors.AccentGreen else TVColors.Primary
                        )
                    ) {
                        Text(
                            text = if (permissionStatus.allCoreGranted) "Done — Launch TVBridge" else "Continue to Launcher",
                            color = Color(0xFF06101B),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    adbCommand: String,
    copied: Boolean,
    onOpenSettings: () -> Unit,
    onCopyAdb: () -> Unit
) {
    val statusColor = if (granted) TVColors.AccentGreen else TVColors.AccentAmber

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TVColors.Surface)
            .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(statusColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = statusColor, modifier = Modifier.size(20.dp))
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TVColors.TextPrimary
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(statusColor.copy(alpha = 0.18f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (granted) "GRANTED" else "REQUIRED",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }
                    Text(
                        text = description,
                        fontSize = 12.sp,
                        color = TVColors.TextSecondary
                    )
                }
            }

            if (!granted) {
                Button(
                    onClick = onOpenSettings,
                    colors = ButtonDefaults.colors(containerColor = TVColors.Primary)
                ) {
                    Icon(
                        Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = Color(0xFF06101B),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(actionLabel, color = Color(0xFF06101B), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        // Exact copy-ready ADB command row
        Surface(
            onClick = onCopyAdb,
            shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(9.dp)),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = TVColors.Background,
                focusedContainerColor = Color(0xFF0F1A30)
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border(
                    border = BorderStroke(1.dp, TVColors.SurfaceBorder),
                    shape = RoundedCornerShape(9.dp)
                ),
                focusedBorder = Border(
                    border = BorderStroke(1.5.dp, TVColors.Primary),
                    shape = RoundedCornerShape(9.dp)
                )
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = adbCommand,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = TVColors.Primary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy ADB Command",
                        tint = if (copied) TVColors.AccentGreen else TVColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (copied) "Copied!" else "Copy ADB",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (copied) TVColors.AccentGreen else TVColors.TextSecondary
                    )
                }
            }
        }
    }
}
