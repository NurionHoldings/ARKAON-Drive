package kr.nurion.arkaon.drive.global.travel
import org.junit.Assert.*
import org.junit.Test
class TravelAssistTest {
    @Test fun network() { assertEquals(TravelIssue.NETWORK, TravelAssist.recognize("인터넷이 안 돼")) }
    @Test fun wakePrefix() { assertEquals(TravelIssue.MAP, TravelAssist.recognize("아르카온, 지도 설치 도움")) }
    @Test fun destinationNotIntercepted() { assertNull(TravelAssist.recognize("지도 설치 도움 센터로 가자")) }
    @Test fun liveFallback() { assertTrue(TravelAssist.guidance(TravelIssue.LIVE).contains("현지 지도 안내를 그대로")) }
    @Test fun allHaveGuidance() { TravelIssue.values().forEach { assertTrue(TravelAssist.guidance(it).isNotBlank()) } }
}
