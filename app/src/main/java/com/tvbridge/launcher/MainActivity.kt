package com.tvbridge.launcher

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tvbridge.launcher.ui.TVBridgeViewModel
import com.tvbridge.launcher.ui.screens.AppConfigDialog
import com.tvbridge.launcher.ui.screens.HomeScreen
import com.tvbridge.launcher.ui.screens.LocalApkPickerDialog
import com.tvbridge.launcher.ui.screens.PermissionWizardScreen
import com.tvbridge.launcher.ui.screens.SettingsDialog
import com.tvbridge.launcher.ui.screens.WirelessTransferDialog
import com.tvbridge.launcher.ui.theme.TVBridgeTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: TVBridgeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingApkIntent(intent)

        setContent {
            TVBridgeTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val serverState by viewModel.serverState.collectAsStateWithLifecycle()
                val installStatus by viewModel.installStatus.collectAsStateWithLifecycle()

                val apkPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        viewModel.installApkFromUri(uri)
                    }
                }

                // Auto-dismiss transient toast banner
                LaunchedEffect(uiState.toastMessage) {
                    if (uiState.toastMessage != null) {
                        delay(3_200L)
                        viewModel.dismissToast()
                    }
                }

                HomeScreen(
                    uiState = uiState,
                    isServerRunning = serverState.isRunning,
                    onTabSelected = viewModel::onTabSelected,
                    onSearchToggle = viewModel::setSearchExpanded,
                    onSearchQueryChange = viewModel::onSearchQueryChanged,
                    onLaunchApp = viewModel::launchApp,
                    onConfigureApp = viewModel::openAppConfig,
                    onOpenWirelessTransfer = viewModel::openWirelessTransfer,
                    onOpenLocalApkPicker = viewModel::openLocalApkPicker,
                    onOpenPermissions = viewModel::openPermissionWizard,
                    onOpenSettings = viewModel::openSettings,
                    onRefreshApps = viewModel::loadApps
                )

                uiState.selectedAppForConfig?.let { entry ->
                    AppConfigDialog(
                        entry = entry,
                        onSaveProfile = viewModel::saveAppProfile,
                        onLaunchNow = viewModel::launchApp,
                        onOpenAppInfo = viewModel::openAppInfo,
                        onForceStop = viewModel::forceStopApp,
                        onUninstall = viewModel::uninstallApp,
                        onDismiss = viewModel::closeAppConfig
                    )
                }

                if (uiState.showPermissionWizard) {
                    PermissionWizardScreen(
                        permissionStatus = uiState.permissionStatus,
                        onRefresh = viewModel::refreshPermissions,
                        onDismiss = { viewModel.closePermissionWizard(persistDismiss = true) }
                    )
                }

                if (uiState.showWirelessTransfer) {
                    WirelessTransferDialog(
                        serverState = serverState,
                        installStatus = installStatus,
                        onToggleServer = viewModel::toggleWirelessServer,
                        onInstallApk = viewModel::installReceivedApk,
                        onDeleteApk = viewModel::removeReceivedApk,
                        onDismiss = {
                            viewModel.clearInstallStatus()
                            viewModel.closeWirelessTransfer(stopServer = false)
                        }
                    )
                }

                if (uiState.showLocalApkPicker) {
                    LocalApkPickerDialog(
                        apks = uiState.scannedLocalApks,
                        isScanning = uiState.isScanningLocalApks,
                        installStatus = installStatus,
                        onRescan = viewModel::rescanLocalApks,
                        onBrowseWithSystemPicker = {
                            apkPickerLauncher.launch(
                                arrayOf(
                                    "application/vnd.android.package-archive",
                                    "application/octet-stream"
                                )
                            )
                        },
                        onInstallApk = viewModel::installReceivedApk,
                        onDismiss = {
                            viewModel.clearInstallStatus()
                            viewModel.closeLocalApkPicker()
                        }
                    )
                }

                if (uiState.showSettings) {
                    SettingsDialog(
                        settings = uiState.globalSettings,
                        onSave = viewModel::saveGlobalSettings,
                        onRebuildBanners = viewModel::regenerateBannerCache,
                        onDismiss = viewModel::closeSettings
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onReturnedToLauncher()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingApkIntent(intent)
    }

    private fun handleIncomingApkIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            viewModel.installApkFromUri(uri)
        }
    }
}
