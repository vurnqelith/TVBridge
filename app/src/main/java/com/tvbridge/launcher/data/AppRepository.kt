package com.tvbridge.launcher.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.tvbridge.launcher.media.BannerGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Discovers all launchable TV-native and sideloaded mobile applications across API 26–34,
 * filtering out headless system daemons while keeping user-installed apps and key TV apps.
 */
class AppRepository(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    val bannerGenerator: BannerGenerator
) {

    private val packageManager: PackageManager = context.packageManager

    /**
     * System packages that are pure internal stubs/daemons on TV boxes and should not clutter the drawer.
     */
    private val hiddenSystemPackages = setOf(
        "com.android.tv.settings.overlay",
        "com.android.providers.settings",
        "com.android.systemui",
        "com.android.inputmethod.latin",
        "com.google.android.inputmethod.latin",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.google.android.tts",
        "com.google.android.webview",
        "com.android.webview",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.shell",
        "com.android.keychain",
        "com.android.backupconfirm",
        "com.android.bluetooth",
        "com.android.nfc",
        "com.android.se"
    )

    suspend fun loadInstalledApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val leanbackActivities = queryIntentActivitiesCompat(leanbackIntent)
        val launcherActivities = queryIntentActivitiesCompat(launcherIntent)

        val leanbackPackages = leanbackActivities.mapTo(mutableSetOf()) { it.activityInfo.packageName }
        val resolvedByPackage = linkedMapOf<String, ResolveInfo>()

        // Prefer Leanback entry when an app provides both launcher categories
        leanbackActivities.forEach { info ->
            val pkg = info.activityInfo.packageName
            if (!resolvedByPackage.containsKey(pkg)) {
                resolvedByPackage[pkg] = info
            }
        }
        launcherActivities.forEach { info ->
            val pkg = info.activityInfo.packageName
            if (!resolvedByPackage.containsKey(pkg)) {
                resolvedByPackage[pkg] = info
            }
        }

        val myPackage = context.packageName
        val globalDefaults = preferencesRepository.getGlobalSettingsSnapshot()
        val entries = mutableListOf<AppEntry>()

        for ((pkg, resolveInfo) in resolvedByPackage) {
            if (pkg == myPackage) continue
            if (pkg in hiddenSystemPackages) continue

            val appInfo = resolveInfo.activityInfo.applicationInfo ?: continue
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

            // Skip obscure headless OEM daemons that have no leanback intent and aren't user-installed
            if (isSystem && pkg !in leanbackPackages && shouldFilterSystemDaemon(pkg)) {
                continue
            }

            val label = runCatching {
                resolveInfo.loadLabel(packageManager).toString()
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: pkg

            val pkgInfo = getPackageInfoCompat(pkg)
            val versionName = pkgInfo?.versionName ?: "1.0"
            val versionCode = pkgInfo?.let { getLongVersionCodeCompat(it) } ?: 1L

            val isTvNative = pkg in leanbackPackages
            val category = if (isTvNative) AppCategory.TV_NATIVE else AppCategory.MOBILE_SIDELOADED

            val nativeBanner = loadBannerDrawable(resolveInfo, appInfo)
            val iconDrawable = runCatching { resolveInfo.loadIcon(packageManager) }
                .getOrElse { packageManager.defaultActivityIcon }

            val bannerBitmap = runCatching {
                bannerGenerator.getOrCreateBanner(
                    packageName = pkg,
                    versionCodeLong = versionCode,
                    appLabel = label,
                    nativeBanner = nativeBanner,
                    appIcon = iconDrawable
                )
            }.getOrNull()

            val profile = preferencesRepository.getProfileForPackage(
                packageName = pkg,
                isMobileApp = !isTvNative
            ).let { stored ->
                if (stored.packageName == pkg) stored else stored.copy(
                    orientationMode = if (!isTvNative) OrientationMode.FORCE_LANDSCAPE else globalDefaults.defaultOrientationMode
                )
            }

            entries.add(
                AppEntry(
                    packageName = pkg,
                    label = label,
                    versionName = versionName,
                    category = category,
                    isSystemApp = isSystem,
                    hasLeanbackBanner = nativeBanner != null,
                    bannerBitmap = bannerBitmap,
                    profile = profile
                )
            )
        }

        entries.sortedWith(
            compareByDescending<AppEntry> { it.isFavorite }
                .thenBy { it.label.lowercase() }
        )
    }

    fun getLaunchIntent(packageName: String): Intent? {
        return packageManager.getLeanbackLaunchIntentForPackage(packageName)
            ?: packageManager.getLaunchIntentForPackage(packageName)
    }

    fun launchApp(packageName: String): Boolean {
        val intent = getLaunchIntent(packageName) ?: return false
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun requestUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /**
     * Best-effort background kill (normal Android apps cannot force-stop other apps without root/ADB).
     * Returns true if killBackgroundProcesses was executed, and caller can guide user to App Info if needed.
     */
    fun killBackgroundApp(packageName: String): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return runCatching {
            am.killBackgroundProcesses(packageName)
            true
        }.getOrDefault(false)
    }

    private fun shouldFilterSystemDaemon(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return lower.contains(".overlay") ||
            lower.contains(".provider.") ||
            lower.contains(".providers.") ||
            lower.contains(".config") ||
            lower.contains(".factorytest") ||
            lower.contains(".engineering") ||
            lower.endsWith(".service") ||
            lower.endsWith(".daemon") ||
            lower.endsWith(".stub")
    }

    private fun loadBannerDrawable(resolveInfo: ResolveInfo, appInfo: ApplicationInfo): Drawable? {
        return runCatching {
            val activityBanner = resolveInfo.activityInfo.loadBanner(packageManager)
            if (activityBanner != null) return@runCatching activityBanner
            val appBanner = appInfo.loadBanner(packageManager)
            appBanner
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun queryIntentActivitiesCompat(intent: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }
    }

    @Suppress("DEPRECATION")
    private fun getPackageInfoCompat(packageName: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                packageManager.getPackageInfo(packageName, 0)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun getLongVersionCodeCompat(pkgInfo: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            pkgInfo.versionCode.toLong()
        }
    }
}
