package com.nurionholdings.arkaondrive

data class Destination(val label: String, val longitude: Double, val latitude: Double) {
    init {
        require(label.isNotBlank())
        require(longitude in -180.0..180.0 && latitude in -90.0..90.0)
    }
}

// Do not add fictitious or unverified place coordinates.
object SavedDestinations {
    val entries: List<Destination> = emptyList()
    fun findSpoken(spoken: String): Destination? {
        val normalized = spoken.replace(" ", "")
        return entries.firstOrNull {
            normalized.contains(it.label.replace(" ", ""))
        }
    }
}
