package kr.nurion.arkaon.drive.tmap

import kr.nurion.arkaon.drive.logic.CoordinatePolicy
import kr.nurion.arkaon.drive.logic.CoordinateSource
import kr.nurion.arkaon.drive.logic.PlaceCandidate
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object TmapOilSearch {
    fun cheapestGasoline(appKey: String, latitude: Double, longitude: Double): List<PlaceCandidate> {
        val key = appKey.trim()
        if (key.isEmpty() || !CoordinatePolicy.isUsable(latitude, longitude)) return emptyList()
        val url = "https://apis.openapi.sk.com/tmap/oilinfo/aroundOil?version=1&page=1&count=20" +
            "&radius=5&centerLat=$latitude&centerLon=$longitude" +
            "&reqCoordType=WGS84GEO&resCoordType=WGS84GEO&multiPoint=N"
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("appKey", key)
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error(if (code == 401 || code == 403) "T맵 앱 키가 거부되었습니다." else "유가 정보를 읽지 못했습니다.")
            return parse(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(body: String): List<PlaceCandidate> {
        val pois = JSONObject(body).optJSONObject("searchPoiInfo")?.optJSONObject("pois") ?: return emptyList()
        val poi = pois.opt("poi") ?: return emptyList()
        val array = when (poi) {
            is JSONArray -> poi
            is JSONObject -> JSONArray().put(poi)
            else -> JSONArray()
        }
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val price = item.optString("hhPrice").toIntOrNull() ?: continue
                if (price <= 0) continue
                val latitude = item.doubleOrNull("frontLat") ?: item.doubleOrNull("noorLat") ?: continue
                val longitude = item.doubleOrNull("frontLon") ?: item.doubleOrNull("noorLon") ?: continue
                if (!CoordinatePolicy.isUsable(latitude, longitude)) continue
                val name = item.optString("name").trim()
                if (name.isEmpty()) continue
                val address = listOf("upperAddrName", "middleAddrName", "lowerAddrName", "roadName")
                    .map { item.optString(it).trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString(" ")
                add(
                    PlaceCandidate(
                        name = name,
                        address = "$address · 휘발유 ${price}원".trim(' ', '·'),
                        latitude = latitude,
                        longitude = longitude,
                        source = CoordinateSource.TMAP_POI
                    )
                )
            }
        }.sortedBy { priceOf(it) }.take(3)
    }

    private fun priceOf(place: PlaceCandidate): Int {
        return Regex("""(\d+)원""").find(place.address)?.groupValues?.get(1)?.toIntOrNull() ?: Int.MAX_VALUE
    }

    private fun JSONObject.doubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return when (val raw = opt(key)) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull()
            else -> null
        }
    }
}

fun TmapPoiSearch.searchNearby(appKey: String, keyword: String, latitude: Double, longitude: Double): List<PlaceCandidate> {
    val key = appKey.trim()
    if (key.isEmpty() || keyword.isBlank() || !CoordinatePolicy.isUsable(latitude, longitude)) return emptyList()
    val url = "https://apis.openapi.sk.com/tmap/pois?version=1&format=json" +
        "&searchKeyword=${URLEncoder.encode(keyword, "UTF-8")}" +
        "&searchType=all&searchtypCd=R&reqCoordType=WGS84GEO&resCoordType=WGS84GEO" +
        "&centerLat=$latitude&centerLon=$longitude&radius=5&page=1&count=5&multiPoint=N&poiGroupYn=N"
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("Accept", "application/json")
        setRequestProperty("appKey", key)
    }
    return try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) error(if (code == 401 || code == 403) "T맵 앱 키가 거부되었습니다." else "주변 검색에 실패했습니다.")
        return TmapPoiSearch.parseBody(body)
    } finally {
        connection.disconnect()
    }
}
