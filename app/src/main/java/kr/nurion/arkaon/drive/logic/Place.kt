package kr.nurion.arkaon.drive.logic

enum class CoordinateSource {
    TMAP_POI,
    USER_CONFIRMED
}

enum class PlaceRole {
    HOME,
    WORK,
    SAVED,
    HISTORY
}

data class PlaceCandidate(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val source: CoordinateSource
)

data class SavedDestination(
    val id: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val source: CoordinateSource,
    val savedAtEpochMs: Long,
    val role: PlaceRole = PlaceRole.SAVED,
    val alias: String = "",
    val category: String = "",
    val visitCount: Int = 0
)

fun SavedDestination.toCandidate(): PlaceCandidate = PlaceCandidate(
    name = name,
    address = address,
    latitude = latitude,
    longitude = longitude,
    source = source
)
