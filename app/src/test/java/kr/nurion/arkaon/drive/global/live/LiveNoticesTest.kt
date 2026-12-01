package kr.nurion.arkaon.drive.global.live

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveNoticesTest {
    @Test fun offCancelsOnlyArkaon() {
        val text = LiveNotices.afterCommand(LiveSettings(), LiveSettings(mode = LiveMode.LOCAL_ONLY))
        assertTrue(text.contains("대기 문장"))
        assertTrue(text.contains("현지 안내"))
        assertFalse(text.contains("길안내를 시작"))
    }

    @Test fun onDoesNotClaimFeed() {
        val text = LiveNotices.afterCommand(LiveSettings(mode = LiveMode.LOCAL_ONLY), LiveSettings())
        assertTrue(text.contains("데이터가 오기 전"))
        assertFalse(text.contains("수신했습니다"))
    }
}
