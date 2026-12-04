package com.horizon.weather.widget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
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

        val hasLocationPermission =
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        // 1. Refresh current app location (or auto-detect if Automatic mode & no saved locations)
        val appTarget = savedLocations.firstOrNull { loc ->
            currentSnap != null &&
                loc.name.equals(currentSnap.locationName, ignoreCase = true) &&
                loc.region.equals(currentSnap.region, ignoreCase = true)
        } ?: savedLocations.firstOrNull { loc ->
            currentSnap != null && loc.name.equals(currentSnap.locationName, ignoreCase = true)
        } ?: savedLocations.firstOrNull()
            ?: if (WeatherPreferences.loadLocationMode(applicationContext) == LocationMode.AUTOMATIC) {
                runCatching {
                    DeviceLocationProvider(applicationContext).getCurrentLocation(hasLocationPermission = hasLocationPermission)
                }.getOrNull()?.also { resolved ->
                    WeatherPreferences.saveLocations(applicationContext, listOf(resolved))
                }
            } else {
                null
            }

        var anyFetchFailed = false
        var refreshedAppSnap = currentSnap
        if (appTarget != null) {
            runCatching { repo.fetchForecast(appTarget) }
                .onSuccess { fresh ->
                    refreshedAppSnap = fresh
                    WeatherPreferences.saveSnapshot(applicationContext, fresh)
                }
                .onFailure {
                    anyFetchFailed = true
                }
        }

        // 2. Refresh pinned widget location separately if set (avoiding stale desync)
        if (pinnedWidgetLoc != null) {
            val sameAsApp = appTarget != null &&
                pinnedWidgetLoc.name.equals(appTarget.name, ignoreCase = true) &&
                pinnedWidgetLoc.region.equals(appTarget.region, ignoreCase = true)
            val appSnap = refreshedAppSnap
            if (sameAsApp && appSnap != null) {
                WeatherPreferences.saveWidgetSnapshot(applicationContext, appSnap)
            } else {
                runCatching { repo.fetchForecast(pinnedWidgetLoc) }
                    .onSuccess { freshWidget ->
                        WeatherPreferences.saveWidgetSnapshot(applicationContext, freshWidget)
                    }
                    .onFailure {
                        anyFetchFailed = true
                    }
            }
        }

        // 3. Recompose / update all placed Horizon widgets & send optional alert notifications
        updateAllHorizonWidgets(applicationContext)
        WeatherNotificationHelper.maybeNotify(applicationContext, refreshedAppSnap)

        return if (anyFetchFailed && runAttemptCount < 3) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}

object WidgetRefreshScheduler {
    private const val UNIQUE_WORK_NAME = "horizon_weather_auto_refresh"

    fun schedule(
        context: Context,
        intervalMinutes: Int = WeatherPreferences.loadRefreshIntervalMinutes(context),
        policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.UPDATE,
    ) {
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
            policy,
            request,
        )
    }
}
