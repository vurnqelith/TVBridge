package com.tvbridge.launcher.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tvbridge.launcher.TVBridgeApp
import com.tvbridge.launcher.bridge.BridgeStateHolder
import com.tvbridge.launcher.data.AppCategory
import com.tvbridge.launcher.data.AppEntry
import com.tvbridge.launcher.data.AppFilterTab
import com.tvbridge.launcher.data.AppProfile
import com.tvbridge.launcher.data.GlobalSettings
import com.tvbridge.launcher.data.InstallStatus
import com.tvbridge.launcher.data.PermissionStatus
import com.tvbridge.launcher.data.ReceivedApk
import com.tvbridge.launcher.data.ServerState
import com.tvbridge.launcher.installer.ApkInstallerManager
import com.tvbridge.launcher.service.OrientationOverlayService
import com.tvbridge.launcher.util.PermissionUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class TVBridgeUiState(
    val isLoadingApps: Boolean = true,
    val allApps: List<AppEntry> = emptyList(),
    val filteredApps: List<AppEntry> = emptyList(),
    val selectedTab: AppFilterTab = AppFilterTab.ALL,
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val selectedAppForConfig: AppEntry? = null,
    val showPermissionWizard: Boolean = false,
    val showWirelessTransfer: Boolean = false,
    val showLocalApkPicker: Boolean = false,
    val showSettings: Boolean = false,
    val scannedLocalApks: List<ReceivedApk> = emptyList(),
    val isScanningLocalApks: Boolean = false,
    val globalSettings: GlobalSettings = GlobalSettings(),
    val permissionStatus: PermissionStatus = PermissionStatus(false, false, false),
    val toastMessage: String? = null
)

class TVBridgeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TVBridgeApp
    private val appRepository = app.appRepository
    private val preferencesRepository = app.preferencesRepository
    private val apkInstallerManager = app.apkInstallerManager
    private val wirelessApkServer = app.wirelessApkServer

    private val _uiState = MutableStateFlow(TVBridgeUiState())
    val uiState: StateFlow<TVBridgeUiState> = _uiState.asStateFlow()

    val serverState: StateFlow<ServerState> = wirelessApkServer.state
    val installStatus: StateFlow<InstallStatus> = ApkInstallerManager.installStatus

    val bridgeRuntimeState = BridgeStateHolder.state.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        BridgeStateHolder.state.value
    )

    init {
        refreshPermissions()
        loadApps()

        viewModelScope.launch {
            preferencesRepository.globalSettings.collect { settings ->
                BridgeStateHolder.applyGlobalSettings(settings)
                _uiState.value = _uiState.value.copy(globalSettings = settings)
            }
        }

        viewModelScope.launch {
            app.packageChanges.collect {
                loadApps()
            }
        }

        viewModelScope.launch {
            preferencesRepository.appProfiles.collect { profiles ->
                val current = _uiState.value
                if (current.allApps.isNotEmpty()) {
                    val merged = current.allApps.map { entry ->
                        val updatedProfile = profiles[entry.packageName] ?: entry.profile
                        entry.copy(profile = updatedProfile)
                    }.sortedWith(
                        compareByDescending<AppEntry> { it.isFavorite }
                            .thenBy { it.label.lowercase() }
                    )
                    updateAppsAndFilter(merged)
                }
            }
        }

        viewModelScope.launch {
            preferencesRepository.wizardDismissed.collect { dismissed ->
                val perms = PermissionUtils.checkPermissions(app)
                if (!dismissed && !perms.allCoreGranted) {
                    _uiState.value = _uiState.value.copy(showPermissionWizard = true)
                }
            }
        }

        viewModelScope.launch {
            ApkInstallerManager.installStatus.collect { status ->
                when (status) {
                    is InstallStatus.Success -> {
                        showToast("Installed ${status.fileName}")
                        loadApps()
                    }
                    is InstallStatus.Error -> {
                        showToast(status.message)
                    }
                    else -> Unit
                }
            }
        }
    }

    fun loadApps() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingApps = true)
            val apps = appRepository.loadInstalledApps()
            updateAppsAndFilter(apps, isLoading = false)
        }
    }

    fun onTabSelected(tab: AppFilterTab) {
        val current = _uiState.value.copy(selectedTab = tab)
        _uiState.value = current.copy(
            filteredApps = applyFilters(current.allApps, tab, current.searchQuery)
        )
    }

    fun onSearchQueryChanged(query: String) {
        val current = _uiState.value.copy(searchQuery = query)
        _uiState.value = current.copy(
            filteredApps = applyFilters(current.allApps, current.selectedTab, query)
        )
    }

    fun setSearchExpanded(expanded: Boolean) {
        val nextQuery = if (expanded) _uiState.value.searchQuery else ""
        val current = _uiState.value.copy(isSearchExpanded = expanded, searchQuery = nextQuery)
        _uiState.value = current.copy(
            filteredApps = applyFilters(current.allApps, current.selectedTab, nextQuery)
        )
    }

    fun refreshPermissions() {
        val status = PermissionUtils.checkPermissions(app)
        _uiState.value = _uiState.value.copy(permissionStatus = status)
    }

    fun onReturnedToLauncher() {
        refreshPermissions()
        val settings = _uiState.value.globalSettings
        BridgeStateHolder.clearActiveApp(settings)
        if (settings.defaultOrientationMode != com.tvbridge.launcher.data.OrientationMode.APP_DEFAULT &&
            PermissionUtils.checkPermissions(app).hasOverlayPermission
        ) {
            OrientationOverlayService.applyOrientation(
                app,
                settings.defaultOrientationMode,
                settings.defaultPillarboxRatio
            )
        } else {
            OrientationOverlayService.applyOrientation(
                app,
                com.tvbridge.launcher.data.OrientationMode.APP_DEFAULT
            )
        }
    }

    /**
     * App Launch Monitor pipeline:
     * Applies the app's saved orientation + pillarbox + cursor auto-activation profile
     * immediately before starting the target Activity.
     */
    fun launchApp(entry: AppEntry) {
        val profile = entry.profile
        val global = _uiState.value.globalSettings
        val perms = PermissionUtils.checkPermissions(app)

        BridgeStateHolder.applyAppLaunchProfile(entry.label, profile, global)

        if (perms.hasOverlayPermission &&
            profile.orientationMode != com.tvbridge.launcher.data.OrientationMode.APP_DEFAULT
        ) {
            OrientationOverlayService.applyOrientation(
                context = app,
                mode = profile.orientationMode,
                ratio = profile.pillarboxRatio,
                appLabel = entry.label
            )
        } else if (perms.hasOverlayPermission) {
            OrientationOverlayService.applyOrientation(
                context = app,
                mode = com.tvbridge.launcher.data.OrientationMode.APP_DEFAULT
            )
        }

        val launched = appRepository.launchApp(entry.packageName)
        if (!launched) {
            BridgeStateHolder.clearActiveApp(global)
            showToast("Could not launch ${entry.label}")
        } else if (profile.autoActivateMouse && !perms.hasAccessibilityPermission) {
            showToast("Enable Accessibility in Permission Wizard for Virtual Mouse")
        }
    }

    fun openAppConfig(entry: AppEntry) {
        _uiState.value = _uiState.value.copy(selectedAppForConfig = entry)
    }

    fun closeAppConfig() {
        _uiState.value = _uiState.value.copy(selectedAppForConfig = null)
    }

    fun saveAppProfile(profile: AppProfile) {
        viewModelScope.launch {
            preferencesRepository.saveAppProfile(profile)
            val updatedList = _uiState.value.allApps.map { entry ->
                if (entry.packageName == profile.packageName) entry.copy(profile = profile) else entry
            }.sortedWith(
                compareByDescending<AppEntry> { it.isFavorite }
                    .thenBy { it.label.lowercase() }
            )
            val updatedSelected = updatedList.firstOrNull { it.packageName == profile.packageName }
            updateAppsAndFilter(updatedList)
            _uiState.value = _uiState.value.copy(selectedAppForConfig = updatedSelected)
            showToast("Saved profile for ${updatedSelected?.label ?: profile.packageName}")
        }
    }

    fun toggleFavorite(entry: AppEntry) {
        viewModelScope.launch {
            val isNowFav = preferencesRepository.toggleFavorite(
                entry.packageName,
                entry.category == AppCategory.MOBILE_SIDELOADED
            )
            showToast(if (isNowFav) "Pinned ${entry.label} to Favorites" else "Removed ${entry.label} from Favorites")
        }
    }

    fun openAppInfo(entry: AppEntry) {
        appRepository.openAppInfo(entry.packageName)
    }

    fun forceStopApp(entry: AppEntry) {
        val ok = appRepository.killBackgroundApp(entry.packageName)
        if (ok) {
            showToast("Stopped background tasks for ${entry.label}. Use App Info for full Force Stop.")
        } else {
            showToast("Opening App Info to force stop ${entry.label}")
        }
        appRepository.openAppInfo(entry.packageName)
    }

    fun uninstallApp(entry: AppEntry) {
        closeAppConfig()
        appRepository.requestUninstall(entry.packageName)
    }

    fun saveGlobalSettings(settings: GlobalSettings) {
        viewModelScope.launch {
            preferencesRepository.saveGlobalSettings(settings)
            BridgeStateHolder.applyGlobalSettings(settings)
            showToast("Global settings saved")
        }
    }

    fun openPermissionWizard() {
        refreshPermissions()
        _uiState.value = _uiState.value.copy(showPermissionWizard = true)
    }

    fun closePermissionWizard(persistDismiss: Boolean = true) {
        _uiState.value = _uiState.value.copy(showPermissionWizard = false)
        if (persistDismiss) {
            viewModelScope.launch { preferencesRepository.setWizardDismissed(true) }
        }
    }

    fun openWirelessTransfer() {
        wirelessApkServer.start()
        _uiState.value = _uiState.value.copy(showWirelessTransfer = true)
    }

    fun closeWirelessTransfer(stopServer: Boolean = false) {
        if (stopServer) wirelessApkServer.stop()
        _uiState.value = _uiState.value.copy(showWirelessTransfer = false)
    }

    fun toggleWirelessServer() {
        if (wirelessApkServer.state.value.isRunning) {
            wirelessApkServer.stop()
        } else {
            wirelessApkServer.start()
        }
    }

    fun installReceivedApk(apk: ReceivedApk) {
        viewModelScope.launch {
            apkInstallerManager.installFromFile(File(apk.filePath))
        }
    }

    fun removeReceivedApk(apk: ReceivedApk) {
        wirelessApkServer.removeUploadedApk(apk)
    }

    fun openLocalApkPicker() {
        _uiState.value = _uiState.value.copy(showLocalApkPicker = true)
        rescanLocalApks()
    }

    fun closeLocalApkPicker() {
        _uiState.value = _uiState.value.copy(showLocalApkPicker = false)
    }

    fun rescanLocalApks() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isScanningLocalApks = true)
            val found = apkInstallerManager.scanLocalApks()
            _uiState.value = _uiState.value.copy(
                scannedLocalApks = found,
                isScanningLocalApks = false
            )
        }
    }

    fun installApkFromUri(uri: Uri) {
        viewModelScope.launch {
            apkInstallerManager.installFromUri(uri)
        }
    }

    fun openSettings() {
        _uiState.value = _uiState.value.copy(showSettings = true)
    }

    fun closeSettings() {
        _uiState.value = _uiState.value.copy(showSettings = false)
    }

    fun regenerateBannerCache() {
        viewModelScope.launch {
            appRepository.bannerGenerator.clearAllCaches()
            showToast("Rebuilding TV banners…")
            loadApps()
        }
    }

    fun dismissToast() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }

    fun clearInstallStatus() {
        ApkInstallerManager.resetStatus()
    }

    private fun showToast(message: String) {
        _uiState.value = _uiState.value.copy(toastMessage = message)
    }

    private fun updateAppsAndFilter(apps: List<AppEntry>, isLoading: Boolean = false) {
        val current = _uiState.value
        _uiState.value = current.copy(
            isLoadingApps = isLoading,
            allApps = apps,
            filteredApps = applyFilters(apps, current.selectedTab, current.searchQuery)
        )
    }

    private fun applyFilters(
        apps: List<AppEntry>,
        tab: AppFilterTab,
        query: String
    ): List<AppEntry> {
        val byTab = when (tab) {
            AppFilterTab.ALL -> apps
            AppFilterTab.MOBILE -> apps.filter { it.category == AppCategory.MOBILE_SIDELOADED }
            AppFilterTab.TV -> apps.filter { it.category == AppCategory.TV_NATIVE }
            AppFilterTab.FAVORITES -> apps.filter { it.isFavorite }
        }
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return byTab
        return byTab.filter {
            it.label.lowercase().contains(trimmed) || it.packageName.lowercase().contains(trimmed)
        }
    }

    override fun onCleared() {
        super.onCleared()
        wirelessApkServer.stop()
    }
}
