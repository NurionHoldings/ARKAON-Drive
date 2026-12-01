package kr.nurion.arkaon.drive.global.live
import org.junit.Assert.*
import org.junit.Test
class LiveInterpreterTest {
    private val event = GuidanceEvent("r","e",Maneuver.RIGHT,300,5000)
    private fun engine() = LiveInterpreter().apply { changeRoute("r") }
    @Test fun preservesDistanceAndDirection() { assertEquals("300미터 앞에서 우회전하세요.",engine().plan(event,1000,true,false)?.text) }
    @Test fun localOnly() { val e=engine(); e.configure(LiveSettings(mode=LiveMode.LOCAL_ONLY)); assertNull(e.plan(event,1000,true,false)) }
    @Test fun waitsForOriginal() { assertNull(engine().plan(event,1000,false,false)) }
    @Test fun callActive() { assertNull(engine().plan(event,1000,true,true)) }
    @Test fun expired() { assertNull(engine().plan(event,5000,true,false)) }
    @Test fun wrongRoute() { assertNull(engine().plan(event.copy(routeId="old"),1000,true,false)) }
    @Test fun duplicate() { val e=engine(); assertNotNull(e.plan(event,1000,true,false)); assertNull(e.plan(event,1001,true,false)) }
    @Test fun invalidDistance() { assertNull(engine().plan(event.copy(meters=-1),1000,true,false)) }
    @Test fun delayExpires() { val e=engine(); e.configure(LiveSettings(delayMs=1000)); assertNull(e.plan(event,4500,true,false)) }
    @Test fun resume() { val e=engine(); e.configure(LiveSettings(mode=LiveMode.LOCAL_ONLY)); assertNull(e.plan(event,1000,true,false)); e.configure(LiveSettings()); assertNotNull(e.plan(event,1000,true,false)) }
}
