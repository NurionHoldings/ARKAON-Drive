package kr.nurion.arkaon.drive.global
import org.junit.Assert.assertEquals
import org.junit.Test
class ArkaonPolicyTest {
    private val p = VerifiedPlace("station","서울역",37.55,126.97,"r1")
    private val c = MobilityContext(TravelMode.WALK,"r1",p,"r1","station",true,true)
    @Test fun validWalk() = assertEquals(Decision.ALLOW,ArkaonPolicy.decide(Action.START_WALK,c))
    @Test fun wrongMode() = assertEquals(Decision.REJECT,ArkaonPolicy.decide(Action.HANDOFF_DRIVE,c))
    @Test fun staleConfirmation() = assertEquals(Decision.ASK_CONFIRMATION,ArkaonPolicy.decide(Action.START_WALK,c.copy(confirmedRequestId="old")))
    @Test fun missingProvider() = assertEquals(Decision.REQUIRE_PROVIDER,ArkaonPolicy.decide(Action.START_WALK,c.copy(walkingProviderReady=false)))
    @Test fun invalidCoordinate() = assertEquals(Decision.REJECT,ArkaonPolicy.decide(Action.START_WALK,c.copy(place=p.copy(latitude=Double.NaN))))
    @Test fun noMode() = assertEquals(Decision.ASK_MODE,ArkaonPolicy.decide(Action.START_WALK,c.copy(mode=null)))
    @Test fun noRouteTelemetry() = assertEquals(Decision.REQUIRE_PROVIDER,ArkaonPolicy.decide(Action.REMAINING,c))
}
