package kr.nurion.arkaon.drive.global.travel

enum class TravelIssue { ARRIVAL, MAP, NETWORK, LOCATION, LANGUAGE, LIVE, DESTINATION, TAXI, RETURN }
object TravelAssist {
    fun recognize(text: String): TravelIssue? = when(text.trim().removePrefix("아르카온,").removePrefix("아르카온 ").trim()) {
        "해외 여행 도움" -> TravelIssue.ARRIVAL
        "지도 설치 도움" -> TravelIssue.MAP
        "인터넷이 안 돼" -> TravelIssue.NETWORK
        "위치가 안 잡혀" -> TravelIssue.LOCATION
        "지도 언어 설정" -> TravelIssue.LANGUAGE
        "통역이 안 돼" -> TravelIssue.LIVE
        "목적지 검색 도움" -> TravelIssue.DESTINATION
        "택시 이용 도움" -> TravelIssue.TAXI
        "한국으로 돌아왔어" -> TravelIssue.RETURN
        else -> null
    }
    fun guidance(issue: TravelIssue): String = when(issue) {
        TravelIssue.ARRIVAL -> "안전한 장소에서 여행 국가와 이동수단을 확인하세요. 설정의 지도 후보를 확인할 수 있습니다."
        TravelIssue.MAP -> "설정에서 지도 후보와 설치 상태를 확인하세요. 미확인은 미설치를 뜻하지 않습니다. 공식 설치처에서 직접 확인하세요."
        TravelIssue.NETWORK -> "비행기 모드, 와이파이, 데이터 로밍을 확인하세요. 로밍 요금에 유의하세요. 미리 저장한 오프라인 지도가 있다면 이용하세요."
        TravelIssue.LOCATION -> "안전한 장소에 정차한 뒤 위치 서비스와 앱 위치 권한을 확인하고, 하늘이 보이는 곳에서 다시 시도하세요."
        TravelIssue.LANGUAGE -> "지도 앱의 언어 설정을 확인하세요. 앱마다 지원 언어와 설정 방법이 다릅니다."
        TravelIssue.LIVE -> "공식 안내 데이터 연결 상태를 확인하세요. 연결되지 않았다면 현지 지도 안내를 그대로 이용하세요. 확인되지 않은 방향은 안내하지 않습니다."
        TravelIssue.DESTINATION -> "예약 확인서나 공식 지도에서 현지어 주소를 확인하고 지도 앱에 입력하세요. 운전 중에는 안전하게 정차한 뒤 조작하세요."
        TravelIssue.TAXI -> "예약 확인서나 지도에서 확인한 현지어 목적지 주소를 기사에게 보여주세요."
        TravelIssue.RETURN -> "설정에서 여행 국가를 대한민국으로 변경할지 확인하고 국내 지도와 저장된 설정을 확인하세요."
    }
}
