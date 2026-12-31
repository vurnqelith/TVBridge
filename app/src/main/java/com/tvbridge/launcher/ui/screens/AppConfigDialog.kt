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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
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
import com.tvbridge.launcher.data.AppEntry
import com.tvbridge.launcher.data.AppProfile
import com.tvbridge.launcher.data.CursorSize
import com.tvbridge.launcher.data.OrientationMode
import com.tvbridge.launcher.data.PillarboxRatio
import com.tvbridge.launcher.ui.theme.TVColors

@Composable
fun AppConfigDialog(
    entry: AppEntry,
    onSaveProfile: (AppProfile) -> Unit,
    onLaunchNow: (AppEntry) -> Unit,
    onOpenAppInfo: (AppEntry) -> Unit,
    onForceStop: (AppEntry) -> Unit,
    onUninstall: (AppEntry) -> Unit,
    onDismiss: () -> Unit
) {
    var orientation by remember(entry.packageName) { mutableStateOf(entry.profile.orientationMode) }
    var ratio by remember(entry.packageName) { mutableStateOf(entry.profile.pillarboxRatio) }
    var autoMouse by remember(entry.packageName) { mutableStateOf(entry.profile.autoActivateMouse) }
    var cursorSpeed by remember(entry.packageName) { mutableFloatStateOf(entry.profile.cursorSpeedMultiplier) }
    var cursorSize by remember(entry.packageName) { mutableStateOf(entry.profile.cursorSize) }
    var isFavorite by remember(entry.packageName) { mutableStateOf(entry.profile.isFavorite) }

    val speedOptions = remember { listOf(1.0f, 1.5f, 2.0f, 2.5f, 3.0f) }

    fun currentProfile() = AppProfile(
        packageName = entry.packageName,
        orientationMode = orientation,
        pillarboxRatio = ratio,
        autoActivateMouse = autoMouse,
        cursorSpeedMultiplier = cursorSpeed,
        cursorSize = cursorSize,
        isFavorite = isFavorite
    )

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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header with banner preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        entry.bannerBitmap?.let { bmp ->
                            Image(
                                bitmap = remember(bmp) { bmp.asImageBitmap() },
                                contentDescription = entry.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(116.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                        Column {
                            Text(
                                text = entry.label,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = TVColors.TextPrimary
                            )
                            Text(
                                text = "${entry.packageName}  •  v${entry.versionName}  •  ${entry.category.label}",
                                fontSize = 12.sp,
                                color = TVColors.TextSecondary
                            )
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.colors(containerColor = TVColors.Surface)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                    }
                }

                // 1. Orientation Mode
                SectionHeader("Orientation & Aspect-Ratio Mode")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrientationMode.entries.forEach { mode ->
                        SelectablePill(
                            label = mode.label,
                            selected = orientation == mode,
                            onClick = { orientation = mode }
                        )
                    }
                }

                if (orientation == OrientationMode.SMART_PORTRAIT_PILLARBOX) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Pillarbox Frame:",
                            fontSize = 12.sp,
                            color = TVColors.TextSecondary
                        )
                        PillarboxRatio.entries.forEach { option ->
                            SelectablePill(
                                label = option.label,
                                selected = ratio == option,
                                onClick = { ratio = option }
                            )
                        }
                    }
                }

                // 2. Virtual Mouse Auto-Activation
                SectionHeader("Virtual Mouse & Cursor Profile")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SelectablePill(
                        label = if (autoMouse) "Auto-Activate Mouse: ON" else "Auto-Activate Mouse: OFF",
                        selected = autoMouse,
                        icon = Icons.Rounded.Mouse,
                        accent = if (autoMouse) TVColors.AccentGreen else TVColors.TextSecondary,
                        onClick = { autoMouse = !autoMouse }
                    )

                    SelectablePill(
                        label = if (isFavorite) "Pinned to Favorites" else "Pin to Favorites",
                        selected = isFavorite,
                        icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        accent = TVColors.AccentAmber,
                        onClick = { isFavorite = !isFavorite }
                    )
                }

                // 3. Cursor Speed (1x to 3x)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Cursor Speed:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = TVColors.TextSecondary,
                        modifier = Modifier.width(105.dp)
                    )
                    speedOptions.forEach { speed ->
                        SelectablePill(
                            label = "${speed}x",
                            selected = kotlin.math.abs(cursorSpeed - speed) < 0.1f,
                            onClick = { cursorSpeed = speed }
                        )
                    }
                }

                // 4. Pointer Size
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pointer Size:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = TVColors.TextSecondary,
                        modifier = Modifier.width(105.dp)
                    )
                    CursorSize.entries.forEach { sizeOption ->
                        SelectablePill(
                            label = sizeOption.label,
                            selected = cursorSize == sizeOption,
                            onClick = { cursorSize = sizeOption }
                        )
                    }
                }

                // Divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(TVColors.SurfaceBorder)
                )

                // Quick Actions + Save / Launch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickActionButton(
                            icon = Icons.Rounded.Info,
                            label = "App Info",
                            onClick = { onOpenAppInfo(entry) }
                        )
                        QuickActionButton(
                            icon = Icons.Rounded.StopCircle,
                            label = "Force Stop",
                            onClick = { onForceStop(entry) }
                        )
                        if (!entry.isSystemApp) {
                            QuickActionButton(
                                icon = Icons.Rounded.Delete,
                                label = "Uninstall",
                                tint = TVColors.AccentRed,
                                onClick = { onUninstall(entry) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val updated = currentProfile()
                                onSaveProfile(updated)
                                onDismiss()
                            },
                            colors = ButtonDefaults.colors(containerColor = TVColors.SurfaceHigh)
                        ) {
                            Text("Save Profile", fontWeight = FontWeight.SemiBold, color = TVColors.TextPrimary)
                        }
                        Button(
                            onClick = {
                                val updated = currentProfile()
                                onSaveProfile(updated)
                                onDismiss()
                                onLaunchNow(entry.copy(profile = updated))
                            },
                            colors = ButtonDefaults.colors(containerColor = TVColors.Primary)
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color(0xFF06101B),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save & Launch", fontWeight = FontWeight.Bold, color = Color(0xFF06101B))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        color = TVColors.Primary
    )
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    icon: ImageVector? = null,
    accent: Color = TVColors.Primary,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(10.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) accent.copy(alpha = 0.22f) else TVColors.Surface,
            focusedContainerColor = if (selected) accent.copy(alpha = 0.34f) else TVColors.SurfaceHigh,
            contentColor = if (selected) accent else TVColors.TextSecondary,
            focusedContentColor = TVColors.TextPrimary
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) accent else TVColors.SurfaceBorder
                ),
                shape = RoundedCornerShape(10.dp)
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, TVColors.Primary),
                shape = RoundedCornerShape(10.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            icon?.let {
                Icon(imageVector = it, contentDescription = null, modifier = Modifier.size(15.dp))
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    tint: Color = TVColors.TextPrimary,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(10.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = TVColors.Surface,
            focusedContainerColor = TVColors.SurfaceHigh,
            contentColor = tint
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, TVColors.SurfaceBorder),
                shape = RoundedCornerShape(10.dp)
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, tint),
                shape = RoundedCornerShape(10.dp)
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = tint)
        }
    }
}
