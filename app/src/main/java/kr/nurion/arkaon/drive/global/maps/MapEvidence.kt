package kr.nurion.arkaon.drive.global.maps

enum class Criterion(val weight: Int) {
    MAP_ACCURACY(25), ROUTE_ACCURACY(20), LOCAL_USAGE(15), INTEGRATION(15),
    VISITOR_ACCESS(10), OFFLINE(10), INSTALL_COST(5)
}
data class MapEvidence(val country: String, val mode: MapMode, val mapName: String,
    val criterion: Criterion, val score: Int, val source: String, val checkedAtMs: Long)
object MapEvaluation {
    const val MAX_AGE_MS = 90L * 24 * 60 * 60 * 1000
    // Only reviewed evidence should be passed here. Missing or conflicting evidence is not zero.
    fun score(country: String, mode: MapMode, candidate: MapCandidate,
              evidence: List<MapEvidence>, nowMs: Long): Double? {
        if (nowMs <= 0 || candidate !in MapCatalog.candidates(country, mode)) return null
        val rows = evidence.filter { it.country == country && it.mode == mode && it.mapName == candidate.name }
        if (rows.size != Criterion.values().size || rows.map { it.criterion }.toSet().size != rows.size) return null
        if (rows.any { it.score !in 0..100 || !it.source.startsWith("https://") ||
            it.checkedAtMs <= 0 || it.checkedAtMs > nowMs || nowMs - it.checkedAtMs > MAX_AGE_MS }) return null
        return rows.sumOf { it.score * it.criterion.weight } / 100.0
    }
}
enum class MapConnectionState { NOT_CHECKED, LAUNCHABLE, LAUNCH_REQUESTED, LAUNCH_FAILED }
// External app launch cannot establish route start or live guidance support.
