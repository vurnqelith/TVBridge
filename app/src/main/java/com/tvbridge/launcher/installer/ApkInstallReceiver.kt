package com.tvbridge.launcher.installer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.tvbridge.launcher.data.InstallStatus

class ApkInstallReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_INSTALL_COMMIT = "com.tvbridge.launcher.action.INSTALL_COMMIT"
        const val EXTRA_FILE_NAME = "extra_file_name"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_COMMIT) return

        val fileName = intent.getStringExtra(EXTRA_FILE_NAME) ?: "app.apk"
        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE
        )
        val packageName = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = getParcelableIntentCompat(intent, Intent.EXTRA_INTENT)
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ApkInstallerManager.updateStatus(InstallStatus.PendingUserAction(fileName))
                    runCatching {
                        context.startActivity(confirmIntent)
                    }.onFailure { err ->
                        ApkInstallerManager.updateStatus(
                            InstallStatus.Error(
                                fileName,
                                err.localizedMessage ?: "Failed to open system install prompt."
                            )
                        )
                    }
                } else {
                    ApkInstallerManager.updateStatus(
                        InstallStatus.Error(fileName, "Missing install confirmation intent.")
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                ApkInstallerManager.updateStatus(InstallStatus.Success(fileName, packageName))
            }

            else -> {
                val humanError = when (status) {
                    PackageInstaller.STATUS_FAILURE_ABORTED -> "Installation cancelled by user."
                    PackageInstaller.STATUS_FAILURE_BLOCKED -> "Installation blocked by device policy."
                    PackageInstaller.STATUS_FAILURE_CONFLICT -> "Conflicts with an existing app signature."
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "APK is incompatible with this TV architecture or Android version."
                    PackageInstaller.STATUS_FAILURE_INVALID -> "The APK file appears corrupted or invalid."
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough free storage on the TV."
                    else -> message ?: "Installation failed (code $status)."
                }
                ApkInstallerManager.updateStatus(InstallStatus.Error(fileName, humanError))
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableIntentCompat(source: Intent, key: String): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            source.getParcelableExtra(key, Intent::class.java)
        } else {
            source.getParcelableExtra(key)
        }
    }
}
