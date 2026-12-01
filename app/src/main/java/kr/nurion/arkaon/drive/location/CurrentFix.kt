package kr.nurion.arkaon.drive.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class CurrentFix(context: Context) {
    private val appContext = context.applicationContext

    @SuppressLint("MissingPermission")
    suspend fun read(): Pair<Double, Double>? = suspendCancellableCoroutine { cont ->
        val manager = appContext.getSystemService(LocationManager::class.java)
        if (manager == null || !permitted()) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        val provider = when {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider == null) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        val last = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        if (last != null && System.currentTimeMillis() - last.time < 120_000) {
            cont.resume(last.latitude to last.longitude)
            return@suspendCancellableCoroutine
        }
        if (Build.VERSION.SDK_INT >= 30) {
            manager.getCurrentLocation(provider, null, appContext.mainExecutor) { location ->
                if (cont.isActive) cont.resume(location.toPair())
            }
        } else {
            @Suppress("DEPRECATION")
            manager.requestSingleUpdate(provider, { location ->
                if (cont.isActive) cont.resume(location.toPair())
            }, Looper.getMainLooper())
        }
    }

    private fun permitted(): Boolean {
        val fine = ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == android.content.pm.PackageManager.PERMISSION_GRANTED ||
            coarse == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    private fun Location?.toPair(): Pair<Double, Double>? = this?.let { latitude to longitude }
}
