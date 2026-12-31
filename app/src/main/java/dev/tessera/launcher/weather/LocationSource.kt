package dev.tessera.launcher.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.OperationCanceledException
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import dev.tessera.launcher.data.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

class LocationSource(private val context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)

    fun allowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    suspend fun current(): Place? = withContext(Dispatchers.IO) {
        if (!allowed()) return@withContext null
        val providers = providers()
        val last = providers.mapNotNull(::lastKnown).maxByOrNull { it.time }
        val recent = last?.takeIf { System.currentTimeMillis() - it.time < RECENT }
        val found = recent ?: providers.firstNotNullOfOrNull { withTimeoutOrNull(TIMEOUT) { locate(it) } } ?: last
        found?.let { place(rounded(it.latitude), rounded(it.longitude)) }
    }

    private fun providers(): List<String> {
        val wanted = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.GPS_PROVIDER)
        }
        return wanted.filter { name -> runCatching { manager.isProviderEnabled(name) }.getOrDefault(false) }
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(provider: String): Location? = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()

    @SuppressLint("MissingPermission")
    internal suspend fun locate(provider: String): Location? = suspendCancellableCoroutine { continuation ->
        val signal = CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(manager, provider, signal, Runnable::run) { if (continuation.isActive) continuation.resume(it) }
        } catch (e: SecurityException) {
            if (continuation.isActive) continuation.resume(null)
        } catch (e: OperationCanceledException) {
            if (continuation.isActive) continuation.resume(null)
        }
    }

    @Suppress("DEPRECATION")
    private fun place(latitude: Double, longitude: Double): Place {
        val address = runCatching { Geocoder(context, Locale.getDefault()).getFromLocation(latitude, longitude, 1)?.firstOrNull() }.getOrNull()
        val name = address?.run { locality ?: subAdminArea ?: adminArea }
        return Place(name ?: "Current location", latitude, longitude)
    }

    private fun rounded(value: Double) = (value * 100).roundToInt() / 100.0

    private companion object {
        const val RECENT = 30 * 60_000L
        const val TIMEOUT = 10_000L
    }
}
