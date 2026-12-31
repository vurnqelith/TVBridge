package com.tvbridge.launcher.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.foundation.lazy.grid.TvGridCells
import androidx.tv.foundation.lazy.grid.TvLazyVerticalGrid
import androidx.tv.foundation.lazy.grid.items
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.tvbridge.launcher.data.AppCategory
import com.tvbridge.launcher.data.AppEntry
import com.tvbridge.launcher.data.AppFilterTab
import com.tvbridge.launcher.ui.TVBridgeUiState
import com.tvbridge.launcher.ui.components.AppCard
import com.tvbridge.launcher.ui.components.TopBar
import com.tvbridge.launcher.ui.theme.TVColors

@Composable
fun HomeScreen(
    uiState: TVBridgeUiState,
    isServerRunning: Boolean,
    onTabSelected: (AppFilterTab) -> Unit,
    onSearchToggle: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onConfigureApp: (AppEntry) -> Unit,
    onOpenWirelessTransfer: () -> Unit,
    onOpenLocalApkPicker: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabCounts = remember(uiState.allApps) {
        mapOf(
            AppFilterTab.ALL to uiState.allApps.size,
            AppFilterTab.MOBILE to uiState.allApps.count { it.category == AppCategory.MOBILE_SIDELOADED },
            AppFilterTab.TV to uiState.allApps.count { it.category == AppCategory.TV_NATIVE },
            AppFilterTab.FAVORITES to uiState.allApps.count { it.isFavorite }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0E172B),
                        TVColors.Background,
                        Color(0xFF050810)
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopBar(
                selectedTab = uiState.selectedTab,
                searchQuery = uiState.searchQuery,
                isSearchExpanded = uiState.isSearchExpanded,
                isServerRunning = isServerRunning,
                permissionStatus = uiState.permissionStatus,
                counts = tabCounts,
                onTabSelected = onTabSelected,
                onSearchToggle = onSearchToggle,
                onSearchQueryChange = onSearchQueryChange,
                onOpenWirelessTransfer = onOpenWirelessTransfer,
                onOpenLocalApkPicker = onOpenLocalApkPicker,
                onOpenPermissions = onOpenPermissions,
                onOpenSettings = onOpenSettings
            )

            when {
                uiState.isLoadingApps && uiState.allApps.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                color = TVColors.Primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Scanning installed apps & generating TV banners…",
                                fontSize = 15.sp,
                                color = TVColors.TextSecondary
                            )
                        }
                    }
                }

                uiState.filteredApps.isEmpty() -> {
                    EmptyStateView(
                        selectedTab = uiState.selectedTab,
                        searchQuery = uiState.searchQuery,
                        onOpenWirelessTransfer = onOpenWirelessTransfer,
                        onClearSearch = { onSearchToggle(false) },
                        onRefresh = onRefreshApps
                    )
                }

                else -> {
                    TvLazyVerticalGrid(
                        columns = TvGridCells.Adaptive(minSize = 190.dp),
                        contentPadding = PaddingValues(
                            start = 36.dp,
                            end = 36.dp,
                            top = 10.dp,
                            bottom = 44.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = uiState.filteredApps,
                            key = { it.packageName }
                        ) { entry ->
                            AppCard(
                                entry = entry,
                                showLabel = uiState.globalSettings.showAppLabels,
                                onLaunch = { onLaunchApp(entry) },
                                onLongPress = { onConfigureApp(entry) }
                            )
                        }
                    }
                }
            }
        }

        // Transient bottom toast badge
        AnimatedVisibility(
            visible = uiState.toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
        ) {
            uiState.toastMessage?.let { msg ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xEE101A30))
                        .border(1.dp, TVColors.Primary.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = TVColors.Primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = msg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = TVColors.TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStateView(
    selectedTab: AppFilterTab,
    searchQuery: String,
    onOpenWirelessTransfer: () -> Unit,
    onClearSearch: () -> Unit,
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(36.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(TVColors.Surface.copy(alpha = 0.85f))
                .border(1.dp, TVColors.SurfaceBorder, RoundedCornerShape(20.dp))
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                tint = TVColors.Primary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = when {
                    searchQuery.isNotBlank() -> "No apps match \"$searchQuery\""
                    selectedTab == AppFilterTab.FAVORITES -> "No pinned favorites yet"
                    selectedTab == AppFilterTab.MOBILE -> "No sideloaded mobile apps found"
                    else -> "No apps found"
                },
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = TVColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    searchQuery.isNotBlank() -> "Try another search term or clear the filter."
                    selectedTab == AppFilterTab.FAVORITES -> "Long-press OK on any app tile to pin it here."
                    selectedTab == AppFilterTab.MOBILE -> "Use Wi-Fi APK Transfer to send phone APKs straight to your TV."
                    else -> "Tap Refresh to scan PackageManager again."
                },
                fontSize = 13.sp,
                color = TVColors.TextSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (searchQuery.isNotBlank()) {
                    Button(
                        onClick = onClearSearch,
                        colors = ButtonDefaults.colors(containerColor = TVColors.Primary)
                    ) {
                        Text("Clear Search", color = Color(0xFF06101B), fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onOpenWirelessTransfer,
                        colors = ButtonDefaults.colors(containerColor = TVColors.Primary)
                    ) {
                        Text("Send APK via Wi-Fi", color = Color(0xFF06101B), fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onRefresh,
                        colors = ButtonDefaults.colors(containerColor = TVColors.SurfaceHigh)
                    ) {
                        Text("Refresh Drawer", color = TVColors.TextPrimary)
                    }
                }
            }
        }
    }
}
