package kr.nurion.arkaon.drive.global.live

import android.content.Context
import java.util.Locale

class LivePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("arkaon_live_v1", Context.MODE_PRIVATE)
    private fun key(country: String): String {
        val code = country.uppercase(Locale.ROOT)
        require(code in Locale.getISOCountries())
        return code
    }
    fun country(): String = prefs.getString("country", "JP")?.takeIf { it in Locale.getISOCountries() } ?: "JP"
    fun select(country: String) { prefs.edit().putString("country", key(country)).apply() }
    fun load(country: String): LiveSettings {
        val k = key(country)
        return runCatching {
            LiveSettings(
                mode = LiveMode.valueOf(prefs.getString("$k.mode", "DUAL") ?: "DUAL"),
                volume = prefs.getFloat("$k.volume", 0.9f),
                speed = prefs.getFloat("$k.speed", 1f),
                delayMs = prefs.getLong("$k.delay", 0),
                detail = Detail.valueOf(prefs.getString("$k.detail", "STANDARD") ?: "STANDARD"),
                language = prefs.getString("language", "ko") ?: "ko"
            )
        }.getOrElse { LiveSettings(mode = LiveMode.LOCAL_ONLY) }
    }
    fun selectLanguage(language: String) {
        require(language in GuidanceLanguage.supported())
        prefs.edit().putString("language", language).apply()
    }
    fun save(country: String, value: LiveSettings) {
        val k = key(country)
        prefs.edit().putString("$k.mode", value.mode.name).putFloat("$k.volume", value.volume)
            .putFloat("$k.speed", value.speed).putLong("$k.delay", value.delayMs)
            .putString("$k.detail", value.detail.name).apply()
    }
}
