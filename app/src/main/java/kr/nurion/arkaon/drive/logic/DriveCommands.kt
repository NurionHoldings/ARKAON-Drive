package kr.nurion.arkaon.drive.logic

sealed interface DriveCommand {
    data object Wake : DriveCommand
    data object GoHome : DriveCommand
    data object GoWork : DriveCommand
    data class GoPlace(val query: String) : DriveCommand
    data object NearbyGas : DriveCommand
    data object NearbyParking : DriveCommand
    data object CheapestGas : DriveCommand
    data object ChangeDestination : DriveCommand
    data object Remaining : DriveCommand
    data object StopGuidance : DriveCommand
    data class Recall(val query: String) : DriveCommand
    data object Unknown : DriveCommand
}

object DriveCommands {
    fun parse(transcript: String, wakePhrase: String = "아르카온"): DriveCommand {
        var text = transcript.trim()
        val wake = wakePhrase.trim()
        if (wake.isNotEmpty()) {
            val compactAll = DestinationMatch.normalize(text)
            val wakeCompact = DestinationMatch.normalize(wake)
            if (compactAll == wakeCompact) return DriveCommand.Wake
            if (wakeCompact.length >= 2 && compactAll.startsWith(wakeCompact)) {
                text = text.replaceFirst(wake, "", ignoreCase = true).trim(' ', ',', '.')
                if (DestinationMatch.normalize(text).isEmpty()) return DriveCommand.Wake
            }
        }
        val compact = DestinationMatch.normalize(text)
        if (compact.isEmpty()) return DriveCommand.Unknown
        if (isHome(compact)) return DriveCommand.GoHome
        if (isWork(compact)) return DriveCommand.GoWork
        if (compact.contains("주유소") && listOf("저렴", "싼", "최저").any { compact.contains(it) }) {
            return DriveCommand.CheapestGas
        }
        if (compact.contains("주유소")) return DriveCommand.NearbyGas
        if (compact.contains("주차장")) return DriveCommand.NearbyParking
        if (compact.contains("목적지변경") || compact.contains("목적지바꿔") || compact.contains("목적지바꾸")) {
            return DriveCommand.ChangeDestination
        }
        if (compact.contains("얼마나남") || compact.contains("남은시간") || compact.contains("남은거리") || compact.contains("얼마나걸")) {
            return DriveCommand.Remaining
        }
        if (compact.contains("안내종료") || compact.contains("안내끝") || compact.contains("길안내종료") || compact.contains("안내그만") || compact.contains("안내중지")) {
            return DriveCommand.StopGuidance
        }
        if (listOf("지난번", "저번", "전에갔", "자주가").any { compact.contains(it) }) {
            return DriveCommand.Recall(text)
        }
        val place = destinationOf(text)
        if (place != null) return DriveCommand.GoPlace(place)
        return DriveCommand.Unknown
    }

    private fun isHome(compact: String): Boolean {
        val going = compact.contains("가자") || compact.contains("가줘") || compact.contains("안내")
        return going && (compact.startsWith("집") || compact.startsWith("우리집"))
    }

    private fun isWork(compact: String): Boolean {
        val going = compact.contains("가자") || compact.contains("가줘") || compact.contains("안내")
        return going && (compact.startsWith("회사") || compact.startsWith("직장"))
    }

    private fun destinationOf(text: String): String? {
        val match = Regex("""(.+?)(?:으로|로|에)\s*(?:가(?:자|줘)?|안내)""").find(text.trim()) ?: return null
        val name = match.groupValues[1].trim()
        val compact = DestinationMatch.normalize(name)
        if (compact.length < 2 || compact == "집" || compact == "우리집" || compact == "회사" || compact == "직장") return null
        return name
    }
}

object VisitRecall {
    private val fillers = listOf(
        "지난번에", "지난번", "전에", "갔던", "저번에", "저번", "자주", "가던",
        "가자", "가줘", "으로", "에서", "안내"
    )

    fun tokens(query: String): List<String> {
        var text = " $query "
        fillers.sortedByDescending { it.length }.forEach { filler ->
            text = text.replace(filler, " ")
        }
        return text.split(Regex("\\s+"))
            .map { DestinationMatch.normalize(it) }
            .filter { it.length >= 2 }
            .distinct()
    }

    fun match(query: String, history: List<SavedDestination>): List<SavedDestination> {
        val tokens = tokens(query)
        if (tokens.isEmpty()) return emptyList()
        return history.filter { place ->
            val hay = DestinationMatch.normalize(place.name + place.address + place.alias + place.category)
            tokens.all { token -> loose(token).any { form -> hay.contains(form) } }
        }.sortedByDescending { it.visitCount }
    }

    private fun loose(token: String): List<String> {
        val forms = mutableListOf(token)
        listOf("특별자치시", "광역시", "시", "도", "구", "군").forEach { suffix ->
            if (token.endsWith(suffix) && token.length > suffix.length + 1) {
                forms += token.removeSuffix(suffix)
            }
        }
        return forms
    }
}

object EdcGate {
    const val REMAINING =
        "남은 거리와 시간은 티맵 EDC 안내 데이터를 연결하기 전에는 알려 드리지 않습니다."
    const val STOP =
        "안내 종료는 티맵 EDC 제어 명령이 확인되기 전에는 실행하지 않습니다."
    const val CHANGE =
        "새 목적지를 말씀해 주세요. 진행 중인 티맵 경로를 원격으로 바꾸지는 않습니다."
}
