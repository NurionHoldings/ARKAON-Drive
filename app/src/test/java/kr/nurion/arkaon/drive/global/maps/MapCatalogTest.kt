package kr.nurion.arkaon.drive.global.maps
import org.junit.Assert.*
import org.junit.Test
class MapCatalogTest {
    @Test fun chinaLocalCandidates() { assertEquals(listOf("Amap","Baidu Maps"),MapCatalog.candidates("CN",MapMode.DRIVE).map { it.name }) }
    @Test fun noWazeWalking() { assertFalse(MapCatalog.candidates("US",MapMode.WALK).any { it.name == "Waze" }) }
    @Test fun koreaDriving() { assertEquals("T맵",MapCatalog.candidates("KR",MapMode.DRIVE).first().name) }
    @Test fun unknownCountry() { assertTrue(MapCatalog.candidates("ZZ",MapMode.WALK).isEmpty()) }
    @Test fun unverifiedPackageNotInvented() { assertTrue(MapCatalog.candidates("CN",MapMode.WALK).all { it.packageName == null }) }
}
