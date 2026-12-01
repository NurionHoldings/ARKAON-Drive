package kr.nurion.arkaon.drive.global.maps

enum class MapMode { WALK, DRIVE, TRANSIT }
data class MapCandidate(val name: String, val packageName: String?, val officialSite: String, val modes: Set<MapMode>)
object MapCatalog {
    private val all = MapMode.values().toSet()
    private val google = MapCandidate("Google Maps", "com.google.android.apps.maps", "https://maps.google.com/", all)
    private val waze = MapCandidate("Waze", "com.waze", "https://www.waze.com/", setOf(MapMode.DRIVE))
    private val tmap = MapCandidate("T맵", "com.skt.tmap.ku", "https://www.tmapmobility.com/", setOf(MapMode.DRIVE))
    private val naver = MapCandidate("네이버 지도", "com.nhn.android.nmap", "https://map.naver.com/", all)
    private val amap = MapCandidate("Amap", null, "https://www.amap.com/", all)
    private val baidu = MapCandidate("Baidu Maps", null, "https://map.baidu.com/", all)
    private val navitime = MapCandidate("NAVITIME", null, "https://www.navitime.co.jp/", setOf(MapMode.WALK, MapMode.TRANSIT))
    private val yandex = MapCandidate("Yandex Maps", null, "https://yandex.com/maps/", all)
    private val gis = MapCandidate("2GIS", null, "https://2gis.com/", all)
    private val general = setOf("TW","HK","VN","TH","PH","SG","ID","US","CA","GB","FR","DE","IN","AU","AE","TR")
    // Curated candidates, not verified popularity rankings or live coverage guarantees.
    fun candidates(country: String, mode: MapMode): List<MapCandidate> {
        val list = when (country) {
            "KR" -> if (mode == MapMode.DRIVE) listOf(tmap,naver) else listOf(naver)
            "JP" -> if (mode == MapMode.TRANSIT) listOf(navitime,google) else listOf(google,navitime)
            "CN" -> listOf(amap,baidu)
            "RU" -> listOf(yandex,gis)
            in general -> listOf(google,waze)
            else -> emptyList()
        }
        return list.filter { mode in it.modes }
    }
}
