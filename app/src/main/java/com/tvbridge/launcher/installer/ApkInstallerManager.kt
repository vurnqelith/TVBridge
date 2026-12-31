package com.tvbridge.launcher.installer

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import com.tvbridge.launcher.data.InstallStatus
import com.tvbridge.launcher.data.ReceivedApk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.UUID

/**
 * Modern PackageInstaller.Session manager compatible with Android 8.0–14+ scoped storage.
 * Supports installing from SAF Content URIs, local Files, and USB OTG paths.
 */
class ApkInstallerManager(private val context: Context) {

    companion object {
        private val _installStatus = MutableStateFlow<InstallStatus>(InstallStatus.Idle)
        val installStatus: StateFlow<InstallStatus> = _installStatus.asStateFlow()

        fun updateStatus(status: InstallStatus) {
            _installStatus.value = status
        }

        fun resetStatus() {
            _installStatus.value = InstallStatus.Idle
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    suspend fun installFromFile(file: File): Boolean = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.canRead()) {
            updateStatus(InstallStatus.Error(file.name, "File cannot be read: ${file.name}"))
            return@withContext false
        }
        FileInputStream(file).use { stream ->
            commitSession(
                fileName = file.name,
                inputStream = stream,
                sizeBytes = file.length()
            )
        }
    }

    suspend fun installFromUri(uri: Uri, displayName: String? = null): Boolean =
        withContext(Dispatchers.IO) {
            val resolvedName = displayName
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: "sideload.apk"
            val size = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)

            val stream = runCatching {
                context.contentResolver.openInputStream(uri)
            }.getOrNull()

            if (stream == null) {
                updateStatus(InstallStatus.Error(resolvedName, "Unable to open APK stream."))
                return@withContext false
            }

            stream.use { input ->
                commitSession(
                    fileName = resolvedName,
                    inputStream = input,
                    sizeBytes = size
                )
            }
        }

    /**
     * Scans accessible Downloads, internal sideload cache, and mounted USB OTG directories for APKs.
     */
    suspend fun scanLocalApks(): List<ReceivedApk> = withContext(Dispatchers.IO) {
        val searchRoots = mutableListOf<File>()
        searchRoots.add(File(context.filesDir, "apks"))
        runCatching {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        }.getOrNull()?.let { searchRoots.add(it) }

        // Check mounted USB OTG drives under /storage
        File("/storage").listFiles()?.forEach { child ->
            if (child.isDirectory &&
                child.name != "emulated" &&
                child.name != "self" &&
                child.canRead()
            ) {
                searchRoots.add(child)
            }
        }

        val found = linkedMapOf<String, ReceivedApk>()
        val pm = context.packageManager
        for (root in searchRoots) {
            if (!root.exists() || !root.canRead()) continue
            collectApks(root, depth = 0, maxDepth = 2, pm = pm, out = found)
        }
        found.values.sortedByDescending { it.receivedAtMillis }
    }

    fun inspectApkMetadata(file: File): Triple<String?, String?, String?> {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            }
            if (info != null) {
                val appInfo = info.applicationInfo?.apply {
                    sourceDir = file.absolutePath
                    publicSourceDir = file.absolutePath
                }
                val label = appInfo?.let {
                    runCatching { it.loadLabel(context.packageManager).toString() }.getOrNull()
                }
                Triple(label, info.packageName, info.versionName)
            } else {
                Triple(null, null, null)
            }
        }.getOrDefault(Triple(null, null, null))
    }

    private fun collectApks(
        dir: File,
        depth: Int,
        maxDepth: Int,
        pm: PackageManager,
        out: MutableMap<String, ReceivedApk>
    ) {
        if (depth > maxDepth) return
        val files = dir.listFiles() ?: return
        for (file in files) {
            if (file.isDirectory && !file.name.startsWith(".")) {
                collectApks(file, depth + 1, maxDepth, pm, out)
            } else if (file.isFile && file.name.endsWith(".apk", ignoreCase = true)) {
                if (out.containsKey(file.absolutePath)) continue
                val (label, pkg, ver) = inspectApkMetadata(file)
                out[file.absolutePath] = ReceivedApk(
                    id = UUID.nameUUIDFromBytes(file.absolutePath.toByteArray()).toString(),
                    fileName = file.name,
                    filePath = file.absolutePath,
                    sizeBytes = file.length(),
                    receivedAtMillis = file.lastModified(),
                    appLabel = label,
                    packageName = pkg,
                    versionName = ver
                )
            }
        }
    }

    private fun commitSession(
        fileName: String,
        inputStream: InputStream,
        sizeBytes: Long
    ): Boolean {
        if (!canRequestPackageInstalls()) {
            updateStatus(
                InstallStatus.Error(
                    fileName,
                    "Please allow 'Install unknown apps' permission for TVBridge first."
                )
            )
            openInstallUnknownAppsSettings()
            return false
        }

        updateStatus(InstallStatus.Installing(fileName, "Staging package session…"))

        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            .apply {
                if (sizeBytes > 0L) setSize(sizeBytes)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }

        var sessionId = -1
        var session: PackageInstaller.Session? = null
        return try {
            sessionId = packageInstaller.createSession(params)
            session = packageInstaller.openSession(sessionId)

            val writeSize = if (sizeBytes > 0L) sizeBytes else -1L
            session.openWrite("base.apk", 0, writeSize).use { out ->
                val buffer = ByteArray(64 * 1024)
                var totalRead = 0L
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                    totalRead += read
                }
                session.fsync(out)
            }

            updateStatus(InstallStatus.Installing(fileName, "Verifying & committing APK…"))

            val callbackIntent = Intent(context, ApkInstallReceiver::class.java).apply {
                action = ApkInstallReceiver.ACTION_INSTALL_COMMIT
                putExtra(ApkInstallReceiver.EXTRA_FILE_NAME, fileName)
            }

            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                flags
            )
            session.commit(pendingIntent.intentSender)
            true
        } catch (e: Exception) {
            if (sessionId != -1) {
                runCatching { packageInstaller.abandonSession(sessionId) }
            }
            updateStatus(
                InstallStatus.Error(
                    fileName,
                    e.localizedMessage ?: "Failed to install APK."
                )
            )
            false
        } finally {
            runCatching { session?.close() }
        }
    }
}
