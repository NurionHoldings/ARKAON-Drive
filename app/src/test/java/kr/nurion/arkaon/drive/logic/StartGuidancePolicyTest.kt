package kr.nurion.arkaon.drive.logic
import org.junit.Assert.*
import org.junit.Test
class StartGuidancePolicyTest {
    private val button = GuidanceButton("안내 시작", true, true, true)
    private fun select(buttons: List<GuidanceButton>, pkg: String = "com.skt.tmap.ku", confirmed: Boolean = true, fresh: Boolean = true) =
        StartGuidancePolicy.select(pkg, confirmed, fresh, buttons)
    @Test fun exactButton() { assertEquals(0, select(listOf(button))) }
    @Test fun ambiguous() { assertNull(select(listOf(button, button))) }
    @Test fun wrongApp() { assertNull(select(listOf(button), pkg = "other")) }
    @Test fun unconfirmed() { assertNull(select(listOf(button), confirmed = false)) }
    @Test fun stale() { assertNull(select(listOf(button), fresh = false)) }
    @Test fun disabled() { assertNull(select(listOf(button.copy(enabled = false)))) }
    @Test fun command() { assertTrue(StartGuidancePolicy.isCommand("안내해")); assertFalse(StartGuidancePolicy.isCommand("안내해 주세요 식당")) }
    @Test fun noTree() { assertNull(select(emptyList(), confirmed = false, fresh = false)) }
}
