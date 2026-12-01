package kr.nurion.arkaon.drive.global.live

object GuidanceLanguage {
    private data class Phrases(val left: String, val right: String, val straight: String, val arrive: String, val distance: String)
    private val packs = mapOf(
        "ko" to Phrases("좌회전하세요.", "우회전하세요.", "직진하세요.", "목적지에 도착했습니다.", "%d미터 앞에서 "),
        "en" to Phrases("Turn left.", "Turn right.", "Continue straight.", "You have arrived.", "In %d meters, "),
        "ja" to Phrases("左折してください。", "右折してください。", "直進してください。", "目的地に到着しました。", "%dメートル先で"),
        "zh-CN" to Phrases("左转。", "右转。", "直行。", "已到达目的地。", "前方%d米"),
        "zh-TW" to Phrases("左轉。", "右轉。", "直行。", "已抵達目的地。", "前方%d公尺")
    )
    fun supported(): Set<String> = packs.keys.toSet()
    fun render(language: String, maneuver: Maneuver, meters: Int?): String? {
        val p = packs[language] ?: return null
        if (maneuver == Maneuver.ARRIVE) return if (meters == null || meters == 0) p.arrive else null
        if (meters == null || meters !in 0..100000) return null
        val instruction = when(maneuver) {
            Maneuver.LEFT -> p.left
            Maneuver.RIGHT -> p.right
            Maneuver.STRAIGHT -> p.straight
            Maneuver.ARRIVE -> return null
        }
        return if (meters == 0) instruction else String.format(java.util.Locale.ROOT,p.distance,meters) + instruction
    }
}
