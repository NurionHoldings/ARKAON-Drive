package kr.nurion.arkaon.drive.global.live
import org.junit.Assert.*
import org.junit.Test
class LiveCommandsTest {
    @Test fun off() { assertEquals(LiveMode.LOCAL_ONLY,LiveCommands.apply("아르카온, 통역 꺼줘",LiveSettings())!!.mode) }
    @Test fun on() { assertEquals(LiveMode.DUAL,LiveCommands.apply("통역 다시 시작해",LiveSettings(mode=LiveMode.LOCAL_ONLY))!!.mode) }
    @Test fun unrelatedDestination() { assertNull(LiveCommands.apply("통역 센터로 가자",LiveSettings())) }
    @Test fun volumeBound() { assertEquals(0f,LiveCommands.apply("통역 목소리 낮춰",LiveSettings(volume=0f))!!.volume,0.001f) }
    @Test fun speedBound() { assertEquals(0.7f,LiveCommands.apply("통역 천천히 말해줘",LiveSettings(speed=0.7f))!!.speed,0.001f) }
}
