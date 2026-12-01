package kr.nurion.arkaon.drive.global.live

enum class Provider { GOOGLE_SDK, GOOGLE_APP, WAZE, TMAP, AMAP, BAIDU, NAVITIME, YANDEX }
enum class Integration { EMBEDDED_FEED_CANDIDATE, HANDOFF_ONLY, UNVERIFIED }
object ProviderCapabilities {
    fun integration(provider: Provider): Integration = when (provider) {
        Provider.GOOGLE_SDK -> Integration.EMBEDDED_FEED_CANDIDATE
        Provider.WAZE -> Integration.HANDOFF_ONLY
        else -> Integration.UNVERIFIED
    }
    // Documentation alone cannot authorize live speech.
    fun liveReady(provider: Provider, authorized: Boolean, feedVerified: Boolean, originalCompletionVerified: Boolean): Boolean =
        integration(provider) == Integration.EMBEDDED_FEED_CANDIDATE &&
            authorized && feedVerified && originalCompletionVerified
}
