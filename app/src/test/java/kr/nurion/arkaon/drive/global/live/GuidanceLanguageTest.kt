package kr.nurion.arkaon.drive.global.live
import org.junit.Assert.*
import org.junit.Test
class GuidanceLanguageTest {
    @Test fun englishLeft() { assertEquals("In 300 meters, Turn left.", GuidanceLanguage.render("en",Maneuver.LEFT,300)) }
    @Test fun japaneseRight() { assertEquals("200メートル先で右折してください。",GuidanceLanguage.render("ja",Maneuver.RIGHT,200)) }
    @Test fun unsupported() { assertNull(GuidanceLanguage.render("xx",Maneuver.LEFT,100)) }
    @Test fun invalidDistance() { assertNull(GuidanceLanguage.render("ko",Maneuver.RIGHT,-1)) }
    @Test fun arrival() { assertEquals("已抵達目的地。",GuidanceLanguage.render("zh-TW",Maneuver.ARRIVE,null)) }
}
