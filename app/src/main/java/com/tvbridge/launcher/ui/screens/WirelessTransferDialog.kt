package com.tvbridge.launcher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import com.tvbridge.launcher.data.InstallStatus
import com.tvbridge.launcher.data.ReceivedApk
import com.tvbridge.launcher.data.ServerState
import com.tvbridge.launcher.ui.theme.TVColors
import com.tvbridge.launcher.util.NetworkUtils

@Composable
fun WirelessTransferDialog(
    serverState: ServerState,
    installStatus: InstallStatus,
    onToggleServer: () -> Unit,
    onInstallApk: (ReceivedApk) -> Unit,
    onDeleteApk: (ReceivedApk) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.80f)
                .clip(RoundedCornerShape(22.dp))
                .background(TVColors.BackgroundElevated)
                .border(1.5.dp, TVColors.Primary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .padding(26.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (serverState.isRunning) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = if (serverState.isRunning) TVColors.AccentGreen else TVColors.TextMuted,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = "Wireless Wi-Fi APK Transfer",
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = TVColors.TextPrimary
                            )
                            Text(
                                text = serverState.statusMessage,
                                fontSize = 12.sp,
                                color = TVColors.TextSecondary
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onToggleServer,
                            colors = ButtonDefaults.colors(
                                containerColor = if (serverState.isRunning) TVColors.AccentRed.copy(alpha = 0.2f) else TVColors.Primary
                            )
                        ) {
                            Text(
                                text = if (serverState.isRunning) "Stop Server" else "Start Server",
                                color = if (serverState.isRunning) TVColors.AccentRed else Color(0xFF06101B),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.colors(containerColor = TVColors.Surface)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Left column: QR Code + URL
                    Column(
                        modifier = Modifier
                            .width(240.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(TVColors.Surface)
                            .border(1.dp, TVColors.SurfaceBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val qrBmp = remember(serverState.qrBitmap) { serverState.qrBitmap?.asImageBitmap() }
                        if (serverState.isRunning && qrBmp != null) {
                            Box(
                                modifier = Modifier
                                    .size(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = qrBmp,
                                    contentDescription = "QR Code for Wi-Fi APK upload",
                                    modifier = Modifier.size(164.dp)
                                )
                            }
                            Text(
                                text = serverState.serverUrl ?: "",
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = TVColors.Primary
                            )
                            Text(
                                text = "Scan with your phone camera or open the URL in a browser on the same Wi-Fi.",
                                fontSize = 11.sp,
                                color = TVColors.TextSecondary
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(TVColors.Background),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = serverState.errorMessage ?: "Server Stopped",
                                    fontSize = 12.sp,
                                    color = TVColors.TextMuted,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    // Right column: Received APKs queue + Install status
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "RECEIVED APKS (${serverState.receivedApks.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = TVColors.Primary
                        )

                        InstallStatusBanner(installStatus)

                        if (serverState.receivedApks.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(TVColors.Surface)
                                    .border(1.dp, TVColors.SurfaceBorder, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Upload a phone .apk from your browser and it will appear here ready to install.",
                                    fontSize = 13.sp,
                                    color = TVColors.TextSecondary,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(serverState.receivedApks, key = { it.id }) { apk ->
                                    ReceivedApkRow(
                                        apk = apk,
                                        onInstall = { onInstallApk(apk) },
                                        onDelete = { onDeleteApk(apk) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReceivedApkRow(
    apk: ReceivedApk,
    onInstall: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TVColors.Surface)
            .border(1.dp, TVColors.SurfaceBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Rounded.Android,
                contentDescription = null,
                tint = TVColors.AccentGreen,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = apk.appLabel ?: apk.fileName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TVColors.TextPrimary
                )
                Text(
                    text = buildString {
                        append(NetworkUtils.formatByteSize(apk.sizeBytes))
                        if (!apk.versionName.isNullOrBlank()) append("  •  v${apk.versionName}")
                        if (!apk.packageName.isNullOrBlank()) append("  •  ${apk.packageName}")
                    },
                    fontSize = 11.sp,
                    color = TVColors.TextSecondary
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onDelete != null) {
                Surface(
                    onClick = onDelete,
                    shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(8.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = TVColors.Background,
                        focusedContainerColor = TVColors.AccentRed.copy(alpha = 0.25f)
                    ),
                    border = ClickableSurfaceDefaults.border(
                        border = Border(
                            border = BorderStroke(1.dp, TVColors.SurfaceBorder),
                            shape = RoundedCornerShape(8.dp)
                        ),
                        focusedBorder = Border(
                            border = BorderStroke(1.5.dp, TVColors.AccentRed),
                            shape = RoundedCornerShape(8.dp)
                        )
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Remove APK",
                        tint = TVColors.AccentRed,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(16.dp)
                    )
                }
            }
            Button(
                onClick = onInstall,
                colors = ButtonDefaults.colors(containerColor = TVColors.Primary)
            ) {
                Icon(
                    Icons.Rounded.Download,
                    contentDescription = null,
                    tint = Color(0xFF06101B),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Install", color = Color(0xFF06101B), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
internal fun InstallStatusBanner(status: InstallStatus) {
    when (status) {
        InstallStatus.Idle -> Unit
        is InstallStatus.Installing -> StatusPill(
            text = "${status.fileName}: ${status.message}",
            color = TVColors.Primary
        )
        is InstallStatus.PendingUserAction -> StatusPill(
            text = "Confirm installation prompt on screen for ${status.fileName}",
            color = TVColors.AccentAmber
        )
        is InstallStatus.Success -> StatusPill(
            text = "Installed ${status.fileName} successfully!",
            color = TVColors.AccentGreen
        )
        is InstallStatus.Error -> StatusPill(
            text = "${status.fileName}: ${status.message}",
            color = TVColors.AccentRed
        )
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(text = text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = color)
    }
}
