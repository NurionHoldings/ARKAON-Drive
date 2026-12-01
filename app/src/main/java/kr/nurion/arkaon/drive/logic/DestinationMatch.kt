package kr.nurion.arkaon.drive.logic

object DestinationMatch {
    fun normalize(value: String): String = value.lowercase().replace(Regex("[\\s\\-_,.]"), "")

    fun rank(query: String, saved: List<SavedDestination>): List<SavedDestination> {
        val needle = normalize(query)
        if (needle.isEmpty()) return emptyList()
        return saved.mapNotNull { place ->
            val name = normalize(place.name)
            if (name.isEmpty()) return@mapNotNull null
            val score = when {
                name == needle -> 100
                needle.length >= 2 && name.length >= 2 && (name.contains(needle) || needle.contains(name)) -> 70
                else -> 0
            }
            if (score == 0) null else score to place
        }.sortedByDescending { it.first }
            .take(5)
            .map { it.second }
    }
}
