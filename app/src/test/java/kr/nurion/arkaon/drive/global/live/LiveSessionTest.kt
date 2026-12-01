package kr.nurion.arkaon.drive.global.live
import org.junit.Assert.*
import org.junit.Test
class LiveSessionTest {
    private class Output : LiveSpeechOutput {
        var played = 0
        var stops = 0
        override fun stop() { stops++ }
        var accept = true
        override fun speak(plan: SpeechPlan): Boolean { if (accept) played++; return accept }
    }
    private val event = GuidanceEvent("r","e",Maneuver.RIGHT,300,5000)
    private fun session(o: Output) = LiveSession(o).apply {
        connect(Provider.GOOGLE_SDK,true,true,true)
        routeChanged("r")
    }
    @Test fun validSpeech() { val o=Output(); val s=session(o); s.receive(event,1000,true,false); s.tick(1000,true,false,true); assertEquals(1,o.played) }
    @Test fun offCancelsPending() { val o=Output(); val s=session(o); s.receive(event,1000,true,false); s.configure(LiveSettings(mode=LiveMode.LOCAL_ONLY)); s.tick(1000,true,false,true); assertEquals(0,o.played) }
    @Test fun routeCancelsPending() { val o=Output(); val s=session(o); s.receive(event,1000,true,false); s.routeChanged("r2"); s.tick(1000,true,false,true); assertEquals(0,o.played) }
    @Test fun unverifiedProvider() { val o=Output(); val s=session(o); s.connect(Provider.WAZE,true,true,true); s.routeChanged("r"); s.receive(event,1000,true,false); s.tick(1000,true,false,true); assertEquals(0,o.played) }
    @Test fun expiresBeforePlayback() { val o=Output(); val s=session(o); s.receive(event,1000,true,false); s.tick(5000,true,false,true); assertEquals(0,o.played) }
    @Test fun audioLossCancels() { val o=Output(); val s=session(o); s.receive(event,1000,true,false); s.tick(1000,true,false,false); s.tick(1001,true,false,true); assertEquals(0,o.played) }
    @Test fun offStopsActive() { val o=Output(); val s=session(o); s.receive(event,1000,true,false); s.tick(1000,true,false,true); val before=o.stops; s.configure(LiveSettings(mode=LiveMode.LOCAL_ONLY)); assertTrue(o.stops>before) }
    @Test fun expiryStopsActive() {
        val o=Output(); val s=session(o)
        s.receive(event,1000,true,false); s.tick(1000,true,false,true)
        val before=o.stops
        s.tick(4999,true,false,true); assertEquals(before,o.stops)
        s.tick(5000,true,false,true); assertEquals(before+1,o.stops)
        s.tick(5001,true,false,true); assertEquals(before+1,o.stops)
    }
    @Test fun rejectedOutputDoesNotRemainActive() {
        val o=Output().apply { accept=false }; val s=session(o)
        s.receive(event,1000,true,false); s.tick(1000,true,false,true)
        assertEquals(0,o.played)
        val before=o.stops
        s.tick(5000,true,false,true); assertEquals(before,o.stops)
    }
}
