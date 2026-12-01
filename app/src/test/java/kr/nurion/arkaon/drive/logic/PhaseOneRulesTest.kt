package kr.nurion.arkaon.drive.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseOneRulesTest {
    @Test
    fun confirmationWordsStayDistinct() {
        assertEquals(ConfirmWord.Confirm, VoiceIntent.parse("안내해 주세요"))
        assertEquals(ConfirmWord.Confirm, VoiceIntent.parse("네"))
        assertEquals(ConfirmWord.Cancel, VoiceIntent.parse("아니요"))
        assertEquals(ConfirmWord.Cancel, VoiceIntent.parse("안내 취소"))
        assertEquals(ConfirmWord.Next, VoiceIntent.parse("다음"))
        assertEquals(ConfirmWord.Next, VoiceIntent.parse("다른 데"))
        assertEquals(ConfirmWord.Unknown, VoiceIntent.parse("강남역"))
        assertEquals(ConfirmWord.Depart, VoiceIntent.parse("거기로 가자"))
        assertEquals(ConfirmWord.Depart, VoiceIntent.parse("출발해"))
        assertEquals(ConfirmWord.Confirm, VoiceIntent.parse("맞아"))
        assertEquals(ConfirmWord.Select(0, false), VoiceIntent.parse("첫 번째"))
        assertEquals(ConfirmWord.Select(1, true), VoiceIntent.parse("두 번째 출발"))
        assertEquals(ConfirmWord.Next, VoiceIntent.parse("다른 곳 찾아줘"))
        assertEquals(ConfirmWord.Again, VoiceIntent.parse("다시 검색해 줘"))
        assertEquals(ConfirmWord.Cancel, VoiceIntent.parse("안내 종료"))
        assertFalse(DeparturePolicy.mayRequestGuidance(false, ConfirmWord.Depart))
        assertFalse(DeparturePolicy.mayRequestGuidance(false, ConfirmWord.Select(0, true)))
        assertTrue(DeparturePolicy.mayRequestGuidance(true, ConfirmWord.Depart))
        assertTrue(DeparturePolicy.mayRequestGuidance(true, VoiceIntent.parse("안내")))
    }

    @Test
    fun spokenCommandsMatchTheDrivingTable() {
        assertTrue(DriveCommands.parse("아르카온") is DriveCommand.Wake)
        assertTrue(DriveCommands.parse("아르카온, 회사로 가자") is DriveCommand.GoWork)
        assertTrue(DriveCommands.parse("집으로 가자") is DriveCommand.GoHome)
        assertEquals("서울역", (DriveCommands.parse("서울역으로 가자") as DriveCommand.GoPlace).query)
        assertTrue(DriveCommands.parse("가까운 주유소 찾아줘") is DriveCommand.NearbyGas)
        assertTrue(DriveCommands.parse("가까운 주차장 찾아줘") is DriveCommand.NearbyParking)
        assertTrue(DriveCommands.parse("가장 저렴한 주유소 찾아줘") is DriveCommand.CheapestGas)
        assertTrue(DriveCommands.parse("목적지 변경해 줘") is DriveCommand.ChangeDestination)
        assertTrue(DriveCommands.parse("얼마나 남았어?") is DriveCommand.Remaining)
        assertTrue(DriveCommands.parse("안내 종료해 줘") is DriveCommand.StopGuidance)
        assertTrue(DriveCommands.parse("지난번에 갔던 세종시 중국집으로 가자") is DriveCommand.Recall)
    }

    @Test
    fun pastVisitNeedsAliasAndPlaceWords() {
        val place = SavedDestination(
            id = "1",
            name = "짜장나라 세종본점",
            address = "세종특별자치시 한누리대로",
            latitude = 36.48,
            longitude = 127.29,
            source = CoordinateSource.TMAP_POI,
            savedAtEpochMs = 1,
            role = PlaceRole.HISTORY,
            alias = "중국집",
            visitCount = 2
        )
        val found = VisitRecall.match("지난번에 갔던 세종시 중국집으로 가자", listOf(place))
        assertEquals(listOf(place), found)
        assertTrue(VisitRecall.match("지난번에 갔던 부산 횟집으로 가자", listOf(place)).isEmpty())
    }

    @Test
    fun guidanceEchoIsNotAUserCommand() {
        assertTrue(NavPhraseFilter.isGuidanceEcho("전방 300미터 앞에서 좌회전입니다", "아르카온"))
        assertFalse(NavPhraseFilter.isGuidanceEcho("아르카온 회사로 가자", "아르카온"))
    }

    @Test
    fun openingTmapIsNotGuidanceStart() {
        assertEquals(HandoffStage.APP_OPENED, HandoffPolicy.stage(true, true, true))
        assertEquals(HandoffStage.TMAP_MISSING, HandoffPolicy.stage(true, false, false))
        assertFalse(HandoffPolicy.GUIDANCE_STARTED)
        assertFalse(EdcFindings.executable(EdcSurface.REMAINING_TIME))
        assertFalse(EdcFindings.executable(EdcSurface.STOP_GUIDANCE))
        assertFalse(EdcFindings.executable(EdcSurface.CHANGE_DESTINATION))
    }

    @Test
    fun nameSearchDoesNotStartGuidance() {
        assertEquals(NameSearchStage.SEARCH_OPENED, NameSearchPolicy.stage("서울동부지방법원", true, true))
        assertEquals(NameSearchStage.TMAP_MISSING, NameSearchPolicy.stage("서울동부지방법원", false, false))
        assertEquals(NameSearchStage.QUERY_TOO_SHORT, NameSearchPolicy.stage("역", true, true))
        assertEquals(NameSearchStage.SEARCH_OPEN_FAILED, NameSearchPolicy.stage("서울역", true, false))
        assertFalse(NameSearchPolicy.GUIDANCE_STARTED)
    }

    @Test
    fun installedTmapIsNotGuidance() {
        val line = DriveStatus.line(true, "11.9.1", false, "차량 오디오 없음", false, "아르카온")
        assertTrue(line.contains("T맵 설치됨 11.9.1"))
        assertTrue(line.contains("길안내 미확인"))
        assertFalse(line.contains("안내 중"))
        assertEquals(
            "T맵 안내 중 11.9.1 · 차량 연결됨 · 대기 아르카온",
            DriveStatus.line(true, "11.9.1", true, "차량 연결됨", true, "아르카온")
        )
    }

    @Test
    fun savedPlacesNeedARealNameMatch() {
        val home = sample("집")
        val station = sample("강남역")
        assertEquals(listOf(station), DestinationMatch.rank("강남역", listOf(home, station)))
        assertEquals(listOf(station), DestinationMatch.rank("강남", listOf(home, station)))
        assertEquals(listOf(home), DestinationMatch.rank("집", listOf(home, station)))
        assertTrue(DestinationMatch.rank("역", listOf(station)).isEmpty())
    }

    @Test
    fun coordinatesOutsideKoreaAreRejected() {
        assertTrue(CoordinatePolicy.isUsable(37.5665, 126.9780))
        assertFalse(CoordinatePolicy.isUsable(0.0, 0.0))
        assertFalse(CoordinatePolicy.isUsable(48.8566, 2.3522))
    }

    private fun sample(name: String) = SavedDestination(
        id = name,
        name = name,
        address = "",
        latitude = 37.5,
        longitude = 127.0,
        source = CoordinateSource.USER_CONFIRMED,
        savedAtEpochMs = 0
    )
}
