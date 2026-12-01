package kr.nurion.arkaon.drive.data

import android.content.Context
import kr.nurion.arkaon.drive.AppLinks

class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("arkaon.settings", Context.MODE_PRIVATE)

    var tmapAppKey: String
        get() = prefs.getString(KEY_APP_KEY, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_APP_KEY, value.trim()).apply()

    var updateUrl: String
        get() = prefs.getString(KEY_UPDATE_URL, AppLinks.UPDATE_URL).orEmpty().ifBlank { AppLinks.UPDATE_URL }
        set(value) = prefs.edit().putString(KEY_UPDATE_URL, value.trim()).apply()

    var wakePhrase: String
        get() = prefs.getString(KEY_WAKE, AppLinks.WAKE_DEFAULT).orEmpty().ifBlank { AppLinks.WAKE_DEFAULT }
            .let { if (it == "아카온") AppLinks.WAKE_DEFAULT else it }
        set(value) = prefs.edit().putString(KEY_WAKE, value.trim()).apply()

    var wakeEnabled: Boolean
        get() = prefs.getBoolean(KEY_WAKE_ON, false)
        set(value) = prefs.edit().putBoolean(KEY_WAKE_ON, value).apply()

    var wakeOnlyInCar: Boolean
        get() = prefs.getBoolean(KEY_WAKE_CAR, true)
        set(value) = prefs.edit().putBoolean(KEY_WAKE_CAR, value).apply()

    var historyConsent: Boolean
        get() = prefs.getBoolean(KEY_HISTORY, false)
        set(value) = prefs.edit().putBoolean(KEY_HISTORY, value).apply()

    var pendingDownloadId: Long
        get() = prefs.getLong(KEY_DOWNLOAD, -1L)
        set(value) = prefs.edit().putLong(KEY_DOWNLOAD, value).apply()

    private companion object {
        const val KEY_APP_KEY = "tmap_app_key"
        const val KEY_UPDATE_URL = "update_url"
        const val KEY_WAKE = "wake_phrase"
        const val KEY_WAKE_ON = "wake_enabled"
        const val KEY_WAKE_CAR = "wake_only_car"
        const val KEY_HISTORY = "history_consent"
        const val KEY_DOWNLOAD = "pending_download_id"
    }
}
