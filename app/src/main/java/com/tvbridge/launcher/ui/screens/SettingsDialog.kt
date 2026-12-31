package com.tvbridge.launcher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.tvbridge.launcher.data.CursorSize
import com.tvbridge.launcher.data.GlobalSettings
import com.tvbridge.launcher.data.OrientationMode
import com.tvbridge.launcher.data.PillarboxRatio
import com.tvbridge.launcher.data.ToggleHotkey
import com.tvbridge.launcher.ui.theme.TVColors

@Composable
fun SettingsDialog(
    settings: GlobalSettings,
    onSave: (GlobalSettings) -> Unit,
    onRebuildBanners: () -> Unit,
    onDismiss: () -> Unit
) {
    var defaultOrientation by remember { mutableStateOf(settings.defaultOrientationMode) }
    var defaultRatio by remember { mutableStateOf(settings.defaultPillarboxRatio) }
    var defaultSpeed by remember { mutableFloatStateOf(settings.defaultCursorSpeed) }
    var defaultSize by remember { mutableStateOf(settings.defaultCursorSize) }
    var hotkey by remember { mutableStateOf(settings.toggleHotkey) }
    var autoHide by remember { mutableIntStateOf(settings.autoHideSeconds) }
    var edgeAutoScroll by remember { mutableStateOf(settings.edgeAutoScroll) }
    var showLabels by remember { mutableStateOf(settings.showAppLabels) }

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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Global Bridge Settings",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = TVColors.TextPrimary
                        )
                        Text(
                            text = "Default orientation, mouse toggle hotkey, and cursor physics.",
                            fontSize = 12.sp,
                            color = TVColors.TextSecondary
                        )
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.colors(containerColor = TVColors.Surface)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                    }
                }

                // Hotkey Mode
                SettingLabel("Virtual Mouse Toggle Hotkey")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleHotkey.entries.forEach { option ->
                        SettingPill(
                            label = option.label,
                            selected = hotkey == option,
                            onClick = { hotkey = option }
                        )
                    }
                }

                // Default Orientation
                SettingLabel("Default Orientation")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrientationMode.entries.forEach { option ->
                        SettingPill(
                            label = option.shortLabel,
                            selected = defaultOrientation == option,
                            onClick = { defaultOrientation = option }
                        )
                    }
                }

                // Default Pillarbox Ratio
                SettingLabel("Default Pillarbox Ratio")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillarboxRatio.entries.forEach { option ->
                        SettingPill(
                            label = option.label,
                            selected = defaultRatio == option,
                            onClick = { defaultRatio = option }
                        )
                    }
                }

                // Cursor Speed & Size
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Default Speed:",
                        fontSize = 13.sp,
                        color = TVColors.TextSecondary,
                        modifier = Modifier.width(110.dp)
                    )
                    listOf(1.0f, 1.5f, 2.0f, 2.5f, 3.0f).forEach { sp ->
                        SettingPill(
                            label = "${sp}x",
                            selected = kotlin.math.abs(defaultSpeed - sp) < 0.1f,
                            onClick = { defaultSpeed = sp }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pointer Size:",
                        fontSize = 13.sp,
                        color = TVColors.TextSecondary,
                        modifier = Modifier.width(110.dp)
                    )
                    CursorSize.entries.forEach { option ->
                        SettingPill(
                            label = option.label,
                            selected = defaultSize == option,
                            onClick = { defaultSize = option }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Auto-Hide:",
                        fontSize = 13.sp,
                        color = TVColors.TextSecondary,
                        modifier = Modifier.width(110.dp)
                    )
                    listOf(4, 6, 10, 15).forEach { sec ->
                        SettingPill(
                            label = "${sec}s",
                            selected = autoHide == sec,
                            onClick = { autoHide = sec }
                        )
                    }
                }

                // Toggles
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingPill(
                        label = if (edgeAutoScroll) "Edge Auto-Scroll: ON" else "Edge Auto-Scroll: OFF",
                        selected = edgeAutoScroll,
                        onClick = { edgeAutoScroll = !edgeAutoScroll }
                    )
                    SettingPill(
                        label = if (showLabels) "Show App Labels: ON" else "Show App Labels: OFF",
                        selected = showLabels,
                        onClick = { showLabels = !showLabels }
                    )
                }

                // Gesture Cheat Sheet
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(TVColors.Surface)
                        .border(1.dp, TVColors.SurfaceBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "VIRTUAL MOUSE REMOTE SHORTCUTS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = TVColors.Primary
                    )
                    Text("• D-Pad Tap / Hold: 4px fine nudge / smooth accelerated cursor movement", fontSize = 12.sp, color = TVColors.TextSecondary)
                    Text("• OK Short / Long Press (600ms): Touch Tap / Long-Press drag & context menu", fontSize = 12.sp, color = TVColors.TextSecondary)
                    Text("• Hold Menu/Info + D-Pad: 350ms smooth swipe scrolling", fontSize = 12.sp, color = TVColors.TextSecondary)
                    Text("• Fast-Forward / Rewind (or Menu + Ch+/Ch-): Pinch-to-Zoom In / Out", fontSize = 12.sp, color = TVColors.TextSecondary)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onRebuildBanners,
                        colors = ButtonDefaults.colors(containerColor = TVColors.SurfaceHigh)
                    ) {
                        Text("Rebuild Banner Cache", color = TVColors.TextPrimary, fontSize = 12.sp)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.colors(containerColor = TVColors.Surface)
                        ) {
                            Text("Cancel", color = TVColors.TextSecondary)
                        }
                        Button(
                            onClick = {
                                onSave(
                                    GlobalSettings(
                                        defaultOrientationMode = defaultOrientation,
                                        defaultPillarboxRatio = defaultRatio,
                                        defaultCursorSpeed = defaultSpeed,
                                        defaultCursorSize = defaultSize,
                                        toggleHotkey = hotkey,
                                        autoHideSeconds = autoHide,
                                        edgeAutoScroll = edgeAutoScroll,
                                        showAppLabels = showLabels
                                    )
                                )
                                onDismiss()
                            },
                            colors = ButtonDefaults.colors(containerColor = TVColors.Primary)
                        ) {
                            Text("Save Settings", color = Color(0xFF06101B), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        color = TVColors.Primary
    )
}

@Composable
private fun SettingPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(10.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) TVColors.Primary.copy(alpha = 0.22f) else TVColors.Surface,
            focusedContainerColor = if (selected) TVColors.Primary.copy(alpha = 0.34f) else TVColors.SurfaceHigh,
            contentColor = if (selected) TVColors.Primary else TVColors.TextSecondary,
            focusedContentColor = TVColors.TextPrimary
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) TVColors.Primary else TVColors.SurfaceBorder
                ),
                shape = RoundedCornerShape(10.dp)
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, TVColors.Primary),
                shape = RoundedCornerShape(10.dp)
            )
        )
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
        )
    }
}
