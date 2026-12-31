package com.tvbridge.launcher.ui.screens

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.tvbridge.launcher.data.InstallStatus
import com.tvbridge.launcher.data.ReceivedApk
import com.tvbridge.launcher.ui.theme.TVColors

@Composable
fun LocalApkPickerDialog(
    apks: List<ReceivedApk>,
    isScanning: Boolean,
    installStatus: InstallStatus,
    onRescan: () -> Unit,
    onBrowseWithSystemPicker: () -> Unit,
    onInstallApk: (ReceivedApk) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .clip(RoundedCornerShape(22.dp))
                .background(TVColors.BackgroundElevated)
                .border(1.5.dp, TVColors.Primary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .padding(26.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Local & USB OTG APK Sideloader",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = TVColors.TextPrimary
                        )
                        Text(
                            text = "Scans Downloads, TVBridge cache, and connected USB drives using PackageInstaller.Session.",
                            fontSize = 12.sp,
                            color = TVColors.TextSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRescan,
                            colors = ButtonDefaults.colors(containerColor = TVColors.Surface)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Rescan")
                        }
                        Button(
                            onClick = onBrowseWithSystemPicker,
                            colors = ButtonDefaults.colors(containerColor = TVColors.Primary)
                        ) {
                            Icon(
                                Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = Color(0xFF06101B),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Browse Storage", color = Color(0xFF06101B), fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.colors(containerColor = TVColors.Surface)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                InstallStatusBanner(installStatus)

                when {
                    isScanning -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = TVColors.Primary, modifier = Modifier.size(34.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Scanning local storage & USB drives…", color = TVColors.TextSecondary, fontSize = 13.sp)
                            }
                        }
                    }

                    apks.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(TVColors.Surface)
                                .border(1.dp, TVColors.SurfaceBorder, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No .apk files found in Downloads or USB drives. Use 'Browse Storage' or Wi-Fi APK Transfer.",
                                color = TVColors.TextSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(apks, key = { it.id }) { apk ->
                                ReceivedApkRow(
                                    apk = apk,
                                    onInstall = { onInstallApk(apk) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
