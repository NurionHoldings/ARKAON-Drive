package kr.nurion.arkaon.drive.logic

sealed interface ConfirmWord {
    data object Confirm : ConfirmWord
    data object Depart : ConfirmWord
    data class Select(val index: Int, val proceed: Boolean) : ConfirmWord
    data object Next : ConfirmWord
    data object Again : ConfirmWord
    data object Cancel : ConfirmWord
    data object Unknown : ConfirmWord
}

object VoiceIntent {
    private val ordinals = listOf(
        listOf("첫번째", "첫째", "1번", "1번째"),
        listOf("두번째", "둘째", "2번", "2번째"),
        listOf("세번째", "셋째", "3번", "3번째"),
        listOf("네번째", "넷째", "4번", "4번째"),
        listOf("다섯번째", "다섯째", "5번", "5번째")
    )

    fun parse(transcript: String): ConfirmWord {
        val text = DestinationMatch.normalize(transcript)
        if (text.isEmpty()) return ConfirmWord.Unknown
        if (text == "네" || text == "예" || text == "응" || text == "어") return ConfirmWord.Confirm
        if (text == "아니") return ConfirmWord.Cancel
        val cancel = listOf("취소", "중지", "멈춰", "그만", "닫아", "아니요", "아니야", "틀려", "종료")
        if (cancel.any { text.contains(it) }) return ConfirmWord.Cancel
        if (listOf("다시검색", "다시찾아", "재검색").any { text.contains(it) }) return ConfirmWord.Again
        val ordinal = ordinals.indexOfFirst { forms -> forms.any { text.contains(it) } }
        val depart = text.contains("출발") || text.contains("거기") || text.contains("그곳")
        val confirm = listOf("안내", "확인", "맞아", "좋아", "그래", "시작").any { text.contains(it) }
        if (ordinal >= 0 && (depart || confirm)) return ConfirmWord.Select(ordinal, proceed = true)
        if (ordinal >= 0) return ConfirmWord.Select(ordinal, proceed = false)
        if (listOf("다음", "다른곳", "다른데").any { text.contains(it) }) return ConfirmWord.Next
        if (depart) return ConfirmWord.Depart
        if (confirm) return ConfirmWord.Confirm
        return ConfirmWord.Unknown
    }

    fun ordinalLabel(index: Int): String = when (index) {
        0 -> "첫 번째"
        1 -> "두 번째"
        2 -> "세 번째"
        3 -> "네 번째"
        4 -> "다섯 번째"
        else -> "${index + 1}번째"
    }
}

object DeparturePolicy {
    fun mayRequestGuidance(coordinatesReady: Boolean, command: ConfirmWord): Boolean {
        if (!coordinatesReady) return false
        return when (command) {
            ConfirmWord.Confirm, ConfirmWord.Depart -> true
            is ConfirmWord.Select -> command.proceed
            else -> false
        }
    }
}
