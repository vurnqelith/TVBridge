package com.tvbridge.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.io.IOException

private val Context.tvBridgeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tvbridge_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_ORIENTATION = stringPreferencesKey("default_orientation")
        val DEFAULT_PILLARBOX_RATIO = stringPreferencesKey("default_pillarbox_ratio")
        val DEFAULT_CURSOR_SPEED = floatPreferencesKey("default_cursor_speed")
        val DEFAULT_CURSOR_SIZE = stringPreferencesKey("default_cursor_size")
        val TOGGLE_HOTKEY = stringPreferencesKey("toggle_hotkey")
        val AUTO_HIDE_SECONDS = intPreferencesKey("auto_hide_seconds")
        val EDGE_AUTO_SCROLL = booleanPreferencesKey("edge_auto_scroll")
        val SHOW_APP_LABELS = booleanPreferencesKey("show_app_labels")
        val APP_PROFILES_JSON = stringPreferencesKey("app_profiles_json")
        val WIZARD_DISMISSED = booleanPreferencesKey("wizard_dismissed")
    }

    val globalSettings: Flow<GlobalSettings> = context.tvBridgeDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            GlobalSettings(
                defaultOrientationMode = parseEnum(
                    prefs[Keys.DEFAULT_ORIENTATION],
                    OrientationMode.APP_DEFAULT
                ),
                defaultPillarboxRatio = parseEnum(
                    prefs[Keys.DEFAULT_PILLARBOX_RATIO],
                    PillarboxRatio.RATIO_9_16
                ),
                defaultCursorSpeed = (prefs[Keys.DEFAULT_CURSOR_SPEED] ?: 1.5f).coerceIn(1.0f, 3.0f),
                defaultCursorSize = parseEnum(prefs[Keys.DEFAULT_CURSOR_SIZE], CursorSize.MEDIUM),
                toggleHotkey = parseEnum(prefs[Keys.TOGGLE_HOTKEY], ToggleHotkey.BOTH),
                autoHideSeconds = (prefs[Keys.AUTO_HIDE_SECONDS] ?: 6).coerceIn(2, 30),
                edgeAutoScroll = prefs[Keys.EDGE_AUTO_SCROLL] ?: true,
                showAppLabels = prefs[Keys.SHOW_APP_LABELS] ?: true
            )
        }

    val appProfiles: Flow<Map<String, AppProfile>> = context.tvBridgeDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs -> decodeProfiles(prefs[Keys.APP_PROFILES_JSON]) }

    val wizardDismissed: Flow<Boolean> = context.tvBridgeDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs -> prefs[Keys.WIZARD_DISMISSED] ?: false }

    suspend fun getGlobalSettingsSnapshot(): GlobalSettings = globalSettings.first()

    suspend fun getProfileForPackage(
        packageName: String,
        isMobileApp: Boolean
    ): AppProfile {
        val profiles = appProfiles.first()
        profiles[packageName]?.let { return it }
        val defaults = getGlobalSettingsSnapshot()
        return AppProfile(
            packageName = packageName,
            orientationMode = if (isMobileApp) {
                OrientationMode.FORCE_LANDSCAPE
            } else {
                defaults.defaultOrientationMode
            },
            pillarboxRatio = defaults.defaultPillarboxRatio,
            autoActivateMouse = isMobileApp,
            cursorSpeedMultiplier = defaults.defaultCursorSpeed,
            cursorSize = defaults.defaultCursorSize,
            isFavorite = false
        )
    }

    suspend fun saveAppProfile(profile: AppProfile) {
        context.tvBridgeDataStore.edit { prefs ->
            val current = decodeProfiles(prefs[Keys.APP_PROFILES_JSON]).toMutableMap()
            current[profile.packageName] = profile
            prefs[Keys.APP_PROFILES_JSON] = encodeProfiles(current)
        }
    }

    suspend fun toggleFavorite(packageName: String, isMobileApp: Boolean): Boolean {
        val existing = getProfileForPackage(packageName, isMobileApp)
        val updated = existing.copy(isFavorite = !existing.isFavorite)
        saveAppProfile(updated)
        return updated.isFavorite
    }

    suspend fun saveGlobalSettings(settings: GlobalSettings) {
        context.tvBridgeDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_ORIENTATION] = settings.defaultOrientationMode.name
            prefs[Keys.DEFAULT_PILLARBOX_RATIO] = settings.defaultPillarboxRatio.name
            prefs[Keys.DEFAULT_CURSOR_SPEED] = settings.defaultCursorSpeed.coerceIn(1.0f, 3.0f)
            prefs[Keys.DEFAULT_CURSOR_SIZE] = settings.defaultCursorSize.name
            prefs[Keys.TOGGLE_HOTKEY] = settings.toggleHotkey.name
            prefs[Keys.AUTO_HIDE_SECONDS] = settings.autoHideSeconds.coerceIn(2, 30)
            prefs[Keys.EDGE_AUTO_SCROLL] = settings.edgeAutoScroll
            prefs[Keys.SHOW_APP_LABELS] = settings.showAppLabels
        }
    }

    suspend fun setWizardDismissed(dismissed: Boolean) {
        context.tvBridgeDataStore.edit { prefs ->
            prefs[Keys.WIZARD_DISMISSED] = dismissed
        }
    }

    suspend fun removeProfile(packageName: String) {
        context.tvBridgeDataStore.edit { prefs ->
            val current = decodeProfiles(prefs[Keys.APP_PROFILES_JSON]).toMutableMap()
            if (current.remove(packageName) != null) {
                prefs[Keys.APP_PROFILES_JSON] = encodeProfiles(current)
            }
        }
    }

    private fun decodeProfiles(raw: String?): Map<String, AppProfile> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, AppProfile>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val obj = root.optJSONObject(pkg) ?: continue
                result[pkg] = AppProfile(
                    packageName = pkg,
                    orientationMode = parseEnum(
                        obj.optString("orientationMode"),
                        OrientationMode.FORCE_LANDSCAPE
                    ),
                    pillarboxRatio = parseEnum(
                        obj.optString("pillarboxRatio"),
                        PillarboxRatio.RATIO_9_16
                    ),
                    autoActivateMouse = obj.optBoolean("autoActivateMouse", false),
                    cursorSpeedMultiplier = obj.optDouble("cursorSpeedMultiplier", 1.5)
                        .toFloat()
                        .coerceIn(1.0f, 3.0f),
                    cursorSize = parseEnum(obj.optString("cursorSize"), CursorSize.MEDIUM),
                    isFavorite = obj.optBoolean("isFavorite", false)
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun encodeProfiles(profiles: Map<String, AppProfile>): String {
        val root = JSONObject()
        profiles.forEach { (pkg, profile) ->
            val obj = JSONObject()
                .put("orientationMode", profile.orientationMode.name)
                .put("pillarboxRatio", profile.pillarboxRatio.name)
                .put("autoActivateMouse", profile.autoActivateMouse)
                .put("cursorSpeedMultiplier", profile.cursorSpeedMultiplier.toDouble())
                .put("cursorSize", profile.cursorSize.name)
                .put("isFavorite", profile.isFavorite)
            root.put(pkg, obj)
        }
        return root.toString()
    }

    private inline fun <reified T : Enum<T>> parseEnum(value: String?, default: T): T {
        if (value.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(value) }.getOrDefault(default)
    }
}
