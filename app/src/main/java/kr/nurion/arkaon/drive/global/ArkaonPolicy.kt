package kr.nurion.arkaon.drive.global

enum class TravelMode { WALK, DRIVE }
enum class Action { SEARCH, CONFIRM, CANCEL, START_WALK, HANDOFF_DRIVE, END, REMAINING }
enum class Decision { ALLOW, ASK_MODE, ASK_CONFIRMATION, REQUIRE_PROVIDER, REJECT }
data class VerifiedPlace(val providerId: String, val name: String, val latitude: Double, val longitude: Double, val requestId: String)
data class MobilityContext(val mode: TravelMode?, val requestId: String, val place: VerifiedPlace?, val confirmedRequestId: String?, val confirmedProviderId: String?, val walkingProviderReady: Boolean, val drivingProviderReady: Boolean)
object ArkaonPolicy {
    fun decide(action: Action, c: MobilityContext): Decision {
        if (action == Action.CANCEL || action == Action.SEARCH) return Decision.ALLOW
        if (action == Action.END || action == Action.REMAINING) return Decision.REQUIRE_PROVIDER
        if (c.mode == null) return Decision.ASK_MODE
        val p = c.place ?: return Decision.ASK_CONFIRMATION
        if (p.providerId.isBlank() || p.name.isBlank() || p.requestId != c.requestId ||
            !p.latitude.isFinite() || !p.longitude.isFinite() ||
            p.latitude !in 33.0..39.0 || p.longitude !in 124.0..132.0) return Decision.REJECT
        if (action == Action.CONFIRM) return Decision.ALLOW
        if (c.confirmedRequestId != c.requestId || c.confirmedProviderId != p.providerId) return Decision.ASK_CONFIRMATION
        return when(action) {
            Action.START_WALK -> if (c.mode != TravelMode.WALK) Decision.REJECT else if (c.walkingProviderReady) Decision.ALLOW else Decision.REQUIRE_PROVIDER
            Action.HANDOFF_DRIVE -> if (c.mode != TravelMode.DRIVE) Decision.REJECT else if (c.drivingProviderReady) Decision.ALLOW else Decision.REQUIRE_PROVIDER
            else -> Decision.REJECT
        }
    }
}
