package kr.nurion.arkaon.drive.global.live

enum class LiveMode { DUAL, LOCAL_ONLY }
enum class Maneuver { LEFT, RIGHT, STRAIGHT, ARRIVE }
enum class Detail { SHORT, STANDARD }
data class LiveSettings(
    val mode: LiveMode = LiveMode.DUAL,
    val volume: Float = 0.9f,
    val speed: Float = 1f,
    val delayMs: Long = 0,
    val detail: Detail = Detail.STANDARD,
    val language: String = "ko"
) {
    init {
        require(volume in 0f..1f && speed in 0.7f..1.5f && delayMs in 0..2000)
    }
}
data class GuidanceEvent(
    val routeId: String,
    val eventId: String,
    val maneuver: Maneuver,
    val meters: Int?,
    val expiresAtElapsedMs: Long
)
data class SpeechPlan(val text: String, val volume: Float, val speed: Float, val notBeforeMs: Long, val expiresAtMs: Long, val language: String = "ko")

// Only an authenticated provider adapter may supply events. This core does not capture audio.
class LiveInterpreter {
    private var routeId: String? = null
    private val emitted = mutableSetOf<String>()
    private var settings = LiveSettings()
    fun configure(value: LiveSettings) { settings = value }
    fun changeRoute(id: String?) { if (routeId != id) { routeId = id; emitted.clear() } }
    fun plan(event: GuidanceEvent, nowMs: Long, originalFinished: Boolean, callActive: Boolean): SpeechPlan? {
        if (settings.mode == LiveMode.LOCAL_ONLY || callActive || !originalFinished) return null
        if (routeId.isNullOrBlank() || event.routeId != routeId || event.eventId.isBlank()) return null
        if (event.expiresAtElapsedMs <= nowMs || event.expiresAtElapsedMs - nowMs <= settings.delayMs) return null
        if (event.eventId in emitted || emitted.size >= 4096) return null
        val distance = event.meters
        if (event.maneuver != Maneuver.ARRIVE && (distance == null || distance !in 0..100000)) return null
        if (event.maneuver == Maneuver.ARRIVE && distance != null && distance != 0) return null
        val prefix = if (distance == null || distance == 0) "" else "${distance}미터 앞에서 "
        val instruction = when (event.maneuver) {
            Maneuver.LEFT -> if (settings.detail == Detail.SHORT) "좌회전." else "좌회전하세요."
            Maneuver.RIGHT -> if (settings.detail == Detail.SHORT) "우회전." else "우회전하세요."
            Maneuver.STRAIGHT -> if (settings.detail == Detail.SHORT) "직진." else "직진하세요."
            Maneuver.ARRIVE -> "목적지에 도착했습니다."
        }
        val rendered = if (settings.language == "ko") prefix + instruction else GuidanceLanguage.render(settings.language, event.maneuver, distance) ?: return null
        emitted.add(event.eventId)
        return SpeechPlan(rendered, settings.volume, settings.speed, nowMs + settings.delayMs, event.expiresAtElapsedMs, settings.language)
    }
}
