package kr.nurion.arkaon.drive.logic

data class GuidanceButton(val label: String, val visible: Boolean, val enabled: Boolean, val clickable: Boolean)
object StartGuidancePolicy {
    private const val TMAP = "com.skt.tmap.ku"
    fun isCommand(text: String): Boolean =
        text.trim().replace(Regex("\\s+"), "") in setOf("안내해", "안내시작", "안내시작해", "길안내시작해")
    // Inputs must be obtained from a fresh foreground accessibility tree.
    // Destination matching and explicit permission must be independently verified.
    fun select(packageName: String, confirmedDestination: Boolean, freshRequest: Boolean,
               buttons: List<GuidanceButton>): Int? {
        if (packageName != TMAP || !confirmedDestination || !freshRequest) return null
        return buttons.indices.filter { i ->
            val b = buttons[i]
            b.visible && b.enabled && b.clickable &&
                b.label.trim().replace(Regex("\\s+"), "") == "안내시작"
        }.singleOrNull()
    }
}
