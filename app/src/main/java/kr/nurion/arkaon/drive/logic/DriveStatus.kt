package kr.nurion.arkaon.drive.logic

object DriveStatus {
    fun line(
        tmapInstalled: Boolean,
        tmapVersion: String,
        guidanceVerified: Boolean,
        car: String,
        wakeOn: Boolean,
        wakePhrase: String
    ): String {
        val version = tmapVersion.trim()
        val tmap = when {
            !tmapInstalled -> "T맵 없음"
            guidanceVerified -> "T맵 안내 중 $version".trim()
            version.isEmpty() -> "T맵 설치됨 · 길안내 미확인"
            else -> "T맵 설치됨 $version · 길안내 미확인"
        }
        val wake = if (wakeOn) "대기 $wakePhrase" else "대기 꺼짐"
        return "$tmap · $car · $wake"
    }
}
