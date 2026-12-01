package kr.nurion.arkaon.drive.global.maps
import org.junit.Assert.*
import org.junit.Test
class MapEvidenceTest {
    private val now = MapEvaluation.MAX_AGE_MS * 2
    private val candidate = MapCatalog.candidates("JP",MapMode.WALK).first()
    private val rows = Criterion.values().map { MapEvidence("JP",MapMode.WALK,candidate.name,it,80,"https://example.invalid/test",now) }
    private fun score(r: List<MapEvidence>) = MapEvaluation.score("JP",MapMode.WALK,candidate,r,now)
    @Test fun complete() { assertEquals(80.0,score(rows)!!,0.001) }
    @Test fun missing() { assertNull(score(rows.dropLast(1))) }
    @Test fun duplicate() { assertNull(score(rows + rows.first())) }
    @Test fun stale() { assertNull(score(rows.map { it.copy(checkedAtMs=1) })) }
    @Test fun wrongCountry() { assertNull(score(rows.map { it.copy(country="US") })) }
    @Test fun invalidScore() { assertNull(score(rows.map { it.copy(score=101) })) }
}
