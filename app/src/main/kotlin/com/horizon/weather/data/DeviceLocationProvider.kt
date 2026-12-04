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
import kotlinx.serialization.SerialName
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
                val candidateProviders = buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        add(LocationManager.FUSED_PROVIDER)
                    }
                    add(LocationManager.GPS_PROVIDER)
                    add(LocationManager.NETWORK_PROVIDER)
                    add(LocationManager.PASSIVE_PROVIDER)
                }
                val providers = candidateProviders.filter {
                    runCatching { lm.isProviderEnabled(it) }.getOrDefault(false)
                }

                // 1. Try fresh current fix on API 30+ (FUSED_PROVIDER first on API 31+ for fast accurate indoor/outdoor fix)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && providers.isNotEmpty()) {
                    for (provider in providers.take(3)) {
                        val loc = withTimeoutOrNull(5500L) {
                            requestSingleFix(lm, provider)
                        }
                        if (loc != null) {
                            coords = loc.latitude to loc.longitude
                            break
                        }
                    }
                }

                // 2. Fallback to most accurate recent last-known fix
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
            // zoom=16 returns local town, village, hamlet, or suburb instead of broad metro/county names
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&zoom=16&addressdetails=1"
            val body = httpGet(url)
            val dto = json.decodeFromString<NominatimResponse>(body)
            val addr = dto.address
            val locality = addr?.town
                ?: addr?.village
                ?: addr?.hamlet
                ?: addr?.suburb
                ?: addr?.neighbourhood
                ?: addr?.cityDistrict
                ?: addr?.borough
                ?: addr?.municipality
                ?: addr?.city
                ?: addr?.county
                ?: dto.name
                ?: "Current Location"
            val region = listOfNotNull(
                addr?.county?.takeIf { !it.equals(locality, ignoreCase = true) },
                addr?.state?.takeIf { !it.equals(locality, ignoreCase = true) },
                addr?.country,
            ).distinct().take(2).joinToString(", ")
            locality to region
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
    val hamlet: String? = null,
    val suburb: String? = null,
    val neighbourhood: String? = null,
    val borough: String? = null,
    val municipality: String? = null,
    @SerialName("city_district") val cityDistrict: String? = null,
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
