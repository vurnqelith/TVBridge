package com.tvbridge.launcher.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tvbridge.launcher.TVBridgeApp

class PackageChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_PACKAGE_ADDED &&
            action != Intent.ACTION_PACKAGE_REMOVED &&
            action != Intent.ACTION_PACKAGE_REPLACED
        ) {
            return
        }

        val packageName = intent.data?.schemeSpecificPart ?: return
        val app = context.applicationContext as? TVBridgeApp ?: return
        app.appRepository.bannerGenerator.invalidatePackage(packageName)
        app.notifyPackageChanged(packageName)
    }
}
