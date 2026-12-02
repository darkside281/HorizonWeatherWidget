package com.horizon.weather.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import com.horizon.weather.model.SavedLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

class DeviceLocationProvider(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(hasLocationPermission: Boolean): SavedLocation = withContext(Dispatchers.IO) {
        var coords: Pair<Double, Double>? = null

        if (hasLocationPermission) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (lm != null) {
                val providers = listOf(
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER,
                ).filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

                // 1. Try fresh current fix on API 30+ (short timeout so Waydroid without GPS doesn't stall)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && providers.isNotEmpty()) {
                    for (provider in providers.take(2)) {
                        val loc = withTimeoutOrNull(3500L) {
                            requestSingleFix(lm, provider)
                        }
                        if (loc != null) {
                            coords = loc.latitude to loc.longitude
                            break
                        }
                    }
                }

                // 2. Fallback to best last-known GPS/Network fix
                if (coords == null) {
                    val lastBest = providers
                        .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                        .maxByOrNull { it.time }
                    if (lastBest != null) {
                        coords = lastBest.latitude to lastBest.longitude
                    }
                }
            }
        }

        if (coords != null) {
            val (lat, lon) = coords
            return@withContext reverseGeocode(lat, lon)
        }

        // 3. Fallback for devices/Waydroid without a hardware GPS fix: approximate IP geolocation
        return@withContext fetchIpLocation()
            ?: error("No GPS fix available. Enter a city or coordinates (lat, lon) manually.")
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(lm: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                runCatching {
                    lm.getCurrentLocation(provider, signal, context.mainExecutor) { location ->
                        if (cont.isActive) cont.resume(location)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            } else {
                cont.resume(null)
            }
        }

    suspend fun reverseGeocode(lat: Double, lon: Double): SavedLocation = withContext(Dispatchers.IO) {
        val label = runCatching {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&zoom=10"
            val body = httpGet(url)
            val dto = json.decodeFromString<NominatimResponse>(body)
            val city = dto.address?.city
                ?: dto.address?.town
                ?: dto.address?.village
                ?: dto.address?.county
                ?: dto.name
                ?: "Current Location"
            val region = listOfNotNull(dto.address?.state, dto.address?.country).joinToString(", ")
            city to region
        }.getOrNull()

        SavedLocation(
            name = label?.first ?: String.format(Locale.US, "%.2f, %.2f", lat, lon),
            region = label?.second?.ifBlank { "GPS Location" } ?: "GPS Location",
            latitude = lat,
            longitude = lon,
        )
    }

    private fun fetchIpLocation(): SavedLocation? = runCatching {
        val body = httpGet("https://get.geojs.io/v1/ip/geo.json")
        val dto = json.decodeFromString<GeoJsResponse>(body)
        val lat = dto.latitude?.toDoubleOrNull() ?: return null
        val lon = dto.longitude?.toDoubleOrNull() ?: return null
        val region = listOfNotNull(dto.region, dto.country).filter { it.isNotBlank() }.joinToString(", ")
        SavedLocation(
            name = dto.city?.ifBlank { null } ?: "My Location",
            region = region.ifBlank { "Network Location" },
            latitude = lat,
            longitude = lon,
        )
    }.getOrNull()

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 6000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "HorizonWeatherAndroid/1.0")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("HTTP $code")
            text
        } finally {
            conn.disconnect()
        }
    }
}

@Serializable
private data class NominatimResponse(
    val name: String? = null,
    val address: NominatimAddress? = null,
)

@Serializable
private data class NominatimAddress(
    val city: String? = null,
    val town: String? = null,
    val village: String? = null,
    val county: String? = null,
    val state: String? = null,
    val country: String? = null,
)

@Serializable
private data class GeoJsResponse(
    val city: String? = null,
    val region: String? = null,
    val country: String? = null,
    val latitude: String? = null,
    val longitude: String? = null,
)
