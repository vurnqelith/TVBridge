package com.tvbridge.launcher

import android.app.Application
import com.tvbridge.launcher.data.AppRepository
import com.tvbridge.launcher.data.PreferencesRepository
import com.tvbridge.launcher.installer.ApkInstallerManager
import com.tvbridge.launcher.installer.WirelessApkServer
import com.tvbridge.launcher.media.BannerGenerator
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class TVBridgeApp : Application() {

    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var bannerGenerator: BannerGenerator
        private set
    lateinit var appRepository: AppRepository
        private set
    lateinit var apkInstallerManager: ApkInstallerManager
        private set
    lateinit var wirelessApkServer: WirelessApkServer
        private set

    private val _packageChanges = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val packageChanges: SharedFlow<String> = _packageChanges.asSharedFlow()

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
        bannerGenerator = BannerGenerator(this)
        appRepository = AppRepository(this, preferencesRepository, bannerGenerator)
        apkInstallerManager = ApkInstallerManager(this)
        wirelessApkServer = WirelessApkServer(this, apkInstallerManager)
    }

    fun notifyPackageChanged(packageName: String) {
        _packageChanges.tryEmit(packageName)
    }
}
