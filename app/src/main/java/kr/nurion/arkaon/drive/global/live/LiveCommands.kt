package kr.nurion.arkaon.drive.global.live

import java.util.Locale
object LiveCommands {
    // Exact commands only; do not intercept arbitrary destination queries.
    fun apply(text: String, current: LiveSettings): LiveSettings? {
        val command = text.trim().lowercase(Locale.ROOT).replace(Regex("[,.!?]"), "")
            .removePrefix("아르카온 ").trim().replace(Regex("\\s+"), " ")
        return when(command) {
            "통역 꺼줘", "통역 중지", "현지어만 안내해 줘" -> current.copy(mode = LiveMode.LOCAL_ONLY)
            "통역 켜줘", "통역 다시 시작해", "두 언어 모두" -> current.copy(mode = LiveMode.DUAL)
            "통역 목소리 낮춰" -> current.copy(volume = (current.volume - 0.1f).coerceIn(0f,1f))
            "통역 목소리 높여" -> current.copy(volume = (current.volume + 0.1f).coerceIn(0f,1f))
            "통역 천천히 말해줘" -> current.copy(speed = (current.speed - 0.1f).coerceIn(0.7f,1.5f))
            "통역 빠르게 말해줘" -> current.copy(speed = (current.speed + 0.1f).coerceIn(0.7f,1.5f))
            "통역 간단히 말해줘" -> current.copy(detail = Detail.SHORT)
            "통역 자세히 말해줘" -> current.copy(detail = Detail.STANDARD)
            "통역 기본 설정" -> LiveSettings(language = current.language)
            else -> null
        }
    }
}
