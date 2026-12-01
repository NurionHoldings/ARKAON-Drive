package kr.nurion.arkaon.drive.logic

object CoordinatePolicy {
    fun isUsable(latitude: Double, longitude: Double): Boolean {
        if (!latitude.isFinite() || !longitude.isFinite()) return false
        if (latitude == 0.0 && longitude == 0.0) return false
        return latitude in 32.0..43.5 && longitude in 124.0..132.5
    }
}
