package kr.nurion.arkaon.drive.data

import android.content.Context
import kr.nurion.arkaon.drive.logic.CoordinateSource
import kr.nurion.arkaon.drive.logic.DestinationMatch
import kr.nurion.arkaon.drive.logic.PlaceCandidate
import kr.nurion.arkaon.drive.logic.PlaceRole
import kr.nurion.arkaon.drive.logic.SavedDestination
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs

class DestinationStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("arkaon.places", Context.MODE_PRIVATE)

    fun all(): List<SavedDestination> {
        val raw = prefs.getString(KEY, "[]").orEmpty()
        val array = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val source = runCatching { CoordinateSource.valueOf(item.optString("source")) }
                    .getOrDefault(CoordinateSource.USER_CONFIRMED)
                val role = runCatching { PlaceRole.valueOf(item.optString("role")) }
                    .getOrDefault(PlaceRole.SAVED)
                add(
                    SavedDestination(
                        id = item.optString("id"),
                        name = item.optString("name"),
                        address = item.optString("address"),
                        latitude = item.optDouble("latitude"),
                        longitude = item.optDouble("longitude"),
                        source = source,
                        savedAtEpochMs = item.optLong("savedAtEpochMs"),
                        role = role,
                        alias = item.optString("alias"),
                        category = item.optString("category"),
                        visitCount = item.optInt("visitCount")
                    )
                )
            }
        }.filter { it.id.isNotBlank() && it.name.isNotBlank() }
    }

    fun add(place: SavedDestination) {
        val next = all().filterNot { it.id == place.id } + place
        write(next)
    }

    fun remove(id: String) {
        write(all().filterNot { it.id == id })
    }

    fun roleOf(role: PlaceRole): SavedDestination? = all().lastOrNull { it.role == role }

    fun history(): List<SavedDestination> = all()
        .filter { it.role == PlaceRole.HISTORY }
        .sortedByDescending { it.savedAtEpochMs }

    fun setRole(id: String, role: PlaceRole) {
        write(
            all().map { place ->
                when {
                    place.id == id -> place.copy(role = role)
                    role == PlaceRole.HOME && place.role == PlaceRole.HOME -> place.copy(role = PlaceRole.SAVED)
                    role == PlaceRole.WORK && place.role == PlaceRole.WORK -> place.copy(role = PlaceRole.SAVED)
                    else -> place
                }
            }
        )
    }

    fun rememberVisit(place: PlaceCandidate, spoken: String) {
        val alias = spoken.trim().takeUnless {
            DestinationMatch.normalize(it) == DestinationMatch.normalize(place.name)
        }.orEmpty()
        val current = all()
        val prior = current.firstOrNull {
            it.role == PlaceRole.HISTORY && it.name == place.name && abs(it.latitude - place.latitude) < 0.0005
        }
        val next = if (prior == null) {
            current + SavedDestination(
                id = UUID.randomUUID().toString(),
                name = place.name,
                address = place.address,
                latitude = place.latitude,
                longitude = place.longitude,
                source = place.source,
                savedAtEpochMs = System.currentTimeMillis(),
                role = PlaceRole.HISTORY,
                alias = alias,
                visitCount = 1
            )
        } else {
            current.map { item ->
                if (item.id != prior.id) item else item.copy(
                    savedAtEpochMs = System.currentTimeMillis(),
                    visitCount = item.visitCount + 1,
                    alias = alias.ifBlank { item.alias },
                    address = place.address.ifBlank { item.address }
                )
            }
        }
        val pinned = next.filter { it.role != PlaceRole.HISTORY }
        val visits = next.filter { it.role == PlaceRole.HISTORY }.sortedByDescending { it.savedAtEpochMs }.take(30)
        write(pinned + visits)
    }

    private fun write(places: List<SavedDestination>) {
        val array = JSONArray()
        places.forEach { place ->
            array.put(
                JSONObject()
                    .put("id", place.id)
                    .put("name", place.name)
                    .put("address", place.address)
                    .put("latitude", place.latitude)
                    .put("longitude", place.longitude)
                    .put("source", place.source.name)
                    .put("savedAtEpochMs", place.savedAtEpochMs)
                    .put("role", place.role.name)
                    .put("alias", place.alias)
                    .put("category", place.category)
                    .put("visitCount", place.visitCount)
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private companion object {
        const val KEY = "places"
    }
}
