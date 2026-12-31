package com.tvbridge.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.tvbridge.launcher.data.AppFilterTab
import com.tvbridge.launcher.data.PermissionStatus
import com.tvbridge.launcher.ui.theme.TVColors

@Composable
fun TopBar(
    selectedTab: AppFilterTab,
    searchQuery: String,
    isSearchExpanded: Boolean,
    isServerRunning: Boolean,
    permissionStatus: PermissionStatus,
    counts: Map<AppFilterTab, Int>,
    onTabSelected: (AppFilterTab) -> Unit,
    onSearchToggle: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenWirelessTransfer: () -> Unit,
    onOpenLocalApkPicker: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 18.dp)
    ) {
        // Row 1: Brand + Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(TVColors.Primary, TVColors.Secondary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "TV",
                        color = Color(0xFF06101B),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "TVBridge",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TVColors.TextPrimary
                    )
                    Text(
                        text = "Android TV Compatibility Launcher",
                        fontSize = 11.sp,
                        color = TVColors.TextSecondary
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Search Toggle / Field
                if (isSearchExpanded) {
                    SearchBox(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                        onClose = { onSearchToggle(false) }
                    )
                } else {
                    TopActionChip(
                        icon = Icons.Rounded.Search,
                        label = "Search",
                        onClick = { onSearchToggle(true) }
                    )
                }

                TopActionChip(
                    icon = Icons.Rounded.Wifi,
                    label = if (isServerRunning) "Wi-Fi ON" else "Wi-Fi APK",
                    accentColor = if (isServerRunning) TVColors.AccentGreen else TVColors.Primary,
                    showDot = isServerRunning,
                    onClick = onOpenWirelessTransfer
                )

                TopActionChip(
                    icon = Icons.Rounded.FolderOpen,
                    label = "Local APK",
                    onClick = onOpenLocalApkPicker
                )

                TopActionChip(
                    icon = Icons.Rounded.Shield,
                    label = if (permissionStatus.allCoreGranted) "Bridge Ready" else "Setup Needed",
                    accentColor = if (permissionStatus.allCoreGranted) TVColors.AccentGreen else TVColors.AccentAmber,
                    showDot = true,
                    onClick = onOpenPermissions
                )

                TopIconChip(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Global Settings",
                    onClick = onOpenSettings
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Row 2: Filter Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppFilterTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val count = counts[tab] ?: 0
                Surface(
                    onClick = { onTabSelected(tab) },
                    shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(999.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (isSelected) TVColors.Primary.copy(alpha = 0.2f) else TVColors.Surface,
                        focusedContainerColor = if (isSelected) TVColors.Primary.copy(alpha = 0.32f) else TVColors.SurfaceHigh,
                        contentColor = if (isSelected) TVColors.Primary else TVColors.TextSecondary,
                        focusedContentColor = TVColors.TextPrimary
                    ),
                    border = ClickableSurfaceDefaults.border(
                        border = if (isSelected) {
                            Border(
                                border = BorderStroke(1.5.dp, TVColors.Primary.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(999.dp)
                            )
                        } else {
                            Border(
                                border = BorderStroke(1.dp, TVColors.SurfaceBorder.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(999.dp)
                            )
                        },
                        focusedBorder = Border(
                            border = BorderStroke(2.dp, TVColors.Primary),
                            shape = RoundedCornerShape(999.dp)
                        )
                    ),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tab.label,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (isSelected) TVColors.Primary.copy(alpha = 0.25f)
                                    else TVColors.BackgroundElevated
                                )
                                .padding(horizontal = 7.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = count.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) TVColors.Primary else TVColors.TextMuted
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "OK: Launch  •  Hold OK: App Bridge Settings",
                fontSize = 11.sp,
                color = TVColors.TextMuted
            )
        }
    }
}

@Composable
private fun SearchBox(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .width(240.dp)
            .height(38.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(TVColors.SurfaceHigh)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = TVColors.Primary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search apps…",
                    fontSize = 13.sp,
                    color = TVColors.TextMuted
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = TVColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(TVColors.Primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Surface(
            onClick = onClose,
            shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                focusedContainerColor = TVColors.Primary.copy(alpha = 0.25f)
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close search",
                tint = TVColors.TextSecondary,
                modifier = Modifier
                    .padding(4.dp)
                    .size(14.dp)
            )
        }
    }
}

@Composable
private fun TopActionChip(
    icon: ImageVector,
    label: String,
    accentColor: Color = TVColors.Primary,
    showDot: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(999.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = TVColors.Surface,
            focusedContainerColor = TVColors.SurfaceHigh,
            contentColor = TVColors.TextPrimary,
            focusedContentColor = TVColors.TextPrimary
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(999.dp)
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, accentColor),
                shape = RoundedCornerShape(999.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TopIconChip(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = TVColors.Surface,
            focusedContainerColor = TVColors.SurfaceHigh,
            contentColor = TVColors.TextSecondary,
            focusedContentColor = TVColors.Primary
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, TVColors.SurfaceBorder),
                shape = CircleShape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, TVColors.Primary),
                shape = CircleShape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f)
    ) {
        Box(
            modifier = Modifier.size(36.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
