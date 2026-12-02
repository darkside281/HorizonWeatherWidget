package com.horizon.weather.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.horizon.weather.data.DeviceLocationProvider
import com.horizon.weather.data.LocationMode
import com.horizon.weather.data.OpenMeteoRepository
import com.horizon.weather.data.WeatherPreferences
import java.util.concurrent.TimeUnit

class WeatherRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = OpenMeteoRepository()
        val pinnedWidgetLoc = WeatherPreferences.loadWidgetLocation(applicationContext)
        val savedLocations = WeatherPreferences.loadLocations(applicationContext)
        val currentSnap = WeatherPreferences.loadSnapshotOrNull(applicationContext)

        // 1. Refresh pinned widget location if set
        if (pinnedWidgetLoc != null) {
            runCatching { repo.fetchForecast(pinnedWidgetLoc) }
                .onSuccess { fresh ->
                    WeatherPreferences.saveWidgetSnapshot(applicationContext, fresh)
                }
        } else {
            // 2. Otherwise refresh current app location (or auto-detect if Automatic mode)
            val target = savedLocations.firstOrNull { loc ->
                currentSnap != null && loc.name.equals(currentSnap.locationName, ignoreCase = true)
            } ?: savedLocations.firstOrNull()
                ?: if (WeatherPreferences.loadLocationMode(applicationContext) == LocationMode.AUTOMATIC) {
                    runCatching { DeviceLocationProvider(applicationContext).getCurrentLocation(hasLocationPermission = false) }
                        .getOrNull()
                } else {
                    null
                }

            if (target != null) {
                runCatching { repo.fetchForecast(target) }
                    .onSuccess { fresh ->
                        WeatherPreferences.saveSnapshot(applicationContext, fresh)
                    }
            }
        }

        // 3. Recompose all 6 placed Glance widgets
        updateAllHorizonWidgets(applicationContext)
        return Result.success()
    }
}

object WidgetRefreshScheduler {
    private const val UNIQUE_WORK_NAME = "horizon_weather_auto_refresh"

    fun schedule(context: Context, intervalMinutes: Int = WeatherPreferences.loadRefreshIntervalMinutes(context)) {
        val wm = WorkManager.getInstance(context)
        if (intervalMinutes <= 0) {
            wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val clamped = intervalMinutes.coerceAtLeast(15).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<WeatherRefreshWorker>(clamped, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}
