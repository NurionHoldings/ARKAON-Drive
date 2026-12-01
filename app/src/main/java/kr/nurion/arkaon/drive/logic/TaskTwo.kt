package kr.nurion.arkaon.drive.logic

object NavPhraseFilter {
    private val cues = listOf(
        "좌회전", "우회전", "유턴", "직진", "전방", "미터앞", "킬로미터",
        "제한속도", "과속", "경로를이탈", "경로이탈", "재탐색", "어린이보호",
        "버스전용", "톨게이트", "휴게소", "목적지부근", "안내를종료"
    )

    fun isGuidanceEcho(transcript: String, wakePhrase: String): Boolean {
        val text = DestinationMatch.normalize(transcript)
        val wake = DestinationMatch.normalize(wakePhrase)
        if (text.isEmpty()) return false
        if (wake.length >= 2 && text.contains(wake)) return false
        return cues.any { text.contains(DestinationMatch.normalize(it)) }
    }
}

enum class HandoffStage {
    BLOCKED_COORDINATE,
    TMAP_MISSING,
    APP_OPENED,
    APP_OPEN_FAILED
}

object TripEvents {
    const val SEARCH_REQUESTED = "SEARCH_REQUESTED"
    const val SEARCH_RESULTS_RECEIVED = "SEARCH_RESULTS_RECEIVED"
    const val DESTINATION_CONFIRMED = "DESTINATION_CONFIRMED"
    const val APP_OPENED = "APP_OPENED"
    const val GUIDANCE_REQUESTED = "GUIDANCE_REQUESTED"
    const val GUIDANCE_STARTED = "GUIDANCE_STARTED"
}

object HandoffPolicy {
    const val GUIDANCE_STARTED = false

    fun stage(coordinateOk: Boolean, installed: Boolean, launchSucceeded: Boolean): HandoffStage {
        if (!coordinateOk) return HandoffStage.BLOCKED_COORDINATE
        if (!installed) return HandoffStage.TMAP_MISSING
        return if (launchSucceeded) HandoffStage.APP_OPENED else HandoffStage.APP_OPEN_FAILED
    }
}

enum class NameSearchStage {
    QUERY_TOO_SHORT,
    TMAP_MISSING,
    SEARCH_OPENED,
    SEARCH_OPEN_FAILED
}

object NameSearchPolicy {
    const val GUIDANCE_STARTED = false

    fun stage(query: String, installed: Boolean, launchSucceeded: Boolean): NameSearchStage {
        if (query.trim().length < 2) return NameSearchStage.QUERY_TOO_SHORT
        if (!installed) return NameSearchStage.TMAP_MISSING
        return if (launchSucceeded) NameSearchStage.SEARCH_OPENED else NameSearchStage.SEARCH_OPEN_FAILED
    }
}

enum class EdcSurface {
    RGDATA_LISTED,
    REQUEST_COMMAND_LISTED,
    REMAINING_TIME,
    STOP_GUIDANCE,
    CHANGE_DESTINATION
}

object EdcFindings {
    fun executable(surface: EdcSurface): Boolean = when (surface) {
        EdcSurface.RGDATA_LISTED, EdcSurface.REQUEST_COMMAND_LISTED -> false
        EdcSurface.REMAINING_TIME, EdcSurface.STOP_GUIDANCE, EdcSurface.CHANGE_DESTINATION -> false
    }

    fun note(surface: EdcSurface): String = when (surface) {
        EdcSurface.RGDATA_LISTED -> "EDC 문서에 RGData 수신 항목이 있습니다. 필드 목록은 공개 색인에 없습니다."
        EdcSurface.REQUEST_COMMAND_LISTED -> "requestCommand(SetStatus) 항목이 있습니다. SetStatus 값 목록은 공개 색인에 없습니다."
        EdcSurface.REMAINING_TIME -> "남은 거리와 시간은 Navi SDK TmapDriveGuide에 있습니다. EDC RGData 필드로 확인되지 않았습니다."
        EdcSurface.STOP_GUIDANCE -> "안내 종료 명령 값은 확인되지 않았습니다. finish()는 SDK 종료입니다."
        EdcSurface.CHANGE_DESTINATION -> "안내 중 목적지 변경 명령은 EDC 색인에 없습니다."
    }
}
