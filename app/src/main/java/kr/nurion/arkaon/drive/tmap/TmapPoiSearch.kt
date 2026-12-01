package kr.nurion.arkaon.drive.tmap

import kr.nurion.arkaon.drive.logic.CoordinatePolicy
import kr.nurion.arkaon.drive.logic.CoordinateSource
import kr.nurion.arkaon.drive.logic.PlaceCandidate
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object TmapPoiSearch {
    fun search(appKey: String, keyword: String): List<PlaceCandidate> {
        val key = appKey.trim()
        val query = keyword.trim()
        if (key.isEmpty() || query.length < 2) return emptyList()
        val url = "https://apis.openapi.sk.com/tmap/pois?version=1&format=json" +
            "&searchKeyword=${URLEncoder.encode(query, "UTF-8")}" +
            "&searchType=all&searchtypCd=A&reqCoordType=WGS84GEO&resCoordType=WGS84GEO" +
            "&page=1&count=5&multiPoint=N&poiGroupYn=N"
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
            if (code !in 200..299) error(httpMessage(code))
            return parseBody(body)
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseBody(body: String): List<PlaceCandidate> {
        val root = JSONObject(body)
        val info = root.optJSONObject("searchPoiInfo") ?: return emptyList()
        val pois = info.optJSONObject("pois") ?: return emptyList()
        val poi = pois.opt("poi") ?: return emptyList()
        val array = when (poi) {
            is JSONArray -> poi
            is JSONObject -> JSONArray().put(poi)
            else -> JSONArray()
        }
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val latitude = item.doubleOrNull("frontLat") ?: item.doubleOrNull("noorLat") ?: continue
                val longitude = item.doubleOrNull("frontLon") ?: item.doubleOrNull("noorLon") ?: continue
                if (!CoordinatePolicy.isUsable(latitude, longitude)) continue
                val name = item.optString("name").trim()
                if (name.isEmpty()) continue
                add(
                    PlaceCandidate(
                        name = name,
                        address = addressOf(item),
                        latitude = latitude,
                        longitude = longitude,
                        source = CoordinateSource.TMAP_POI
                    )
                )
            }
        }
    }

    private fun addressOf(item: JSONObject): String {
        val parts = listOf("upperAddrName", "middleAddrName", "lowerAddrName", "roadName")
            .map { item.optString(it).trim() }
            .filter { it.isNotEmpty() }
        if (parts.isNotEmpty()) return parts.joinToString(" ")
        val road = item.optJSONObject("newAddressList")
            ?.optJSONArray("newAddress")
            ?.optJSONObject(0)
            ?.optString("fullAddressRoad")
            .orEmpty()
        return road
    }

    private fun JSONObject.doubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return when (val raw = opt(key)) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull()
            else -> null
        }
    }

    private fun httpMessage(code: Int): String = when (code) {
        401, 403 -> "T맵 앱 키가 거부되었습니다."
        else -> "T맵 검색에 실패했습니다. ($code)"
    }
}
