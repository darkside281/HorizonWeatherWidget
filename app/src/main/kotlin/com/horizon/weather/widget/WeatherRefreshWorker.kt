package com.horizon.weather.widget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.horizon.weather.data.DeviceLocationProvider
import com.horizon.weather.data.LocationMode
import com.horizon.weather.data.OpenMeteoRepository
import com.horizon.weather.data.WeatherPreferences
import kotlinx.coroutines.withTimeoutOrNull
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
        val locationMode = WeatherPreferences.loadLocationMode(applicationContext)

        val hasLocationPermission =
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        // 1. In Automatic mode, try refreshing live device location first so widgets follow your current town
        val liveDetected = if (locationMode == LocationMode.AUTOMATIC && hasLocationPermission) {
            withTimeoutOrNull(8000L) {
                runCatching {
                    DeviceLocationProvider(applicationContext).getCurrentLocation(hasLocationPermission = true)
                }.getOrNull()
            }
        } else {
            null
        }

        val appTarget = if (liveDetected != null) {
            val existingIdx = savedLocations.indexOfFirst {
                it.name.equals(liveDetected.name, ignoreCase = true) &&
                    it.region.equals(liveDetected.region, ignoreCase = true)
            }
            if (existingIdx < 0) {
                WeatherPreferences.saveLocations(applicationContext, savedLocations + liveDetected)
            }
            liveDetected
        } else {
            savedLocations.firstOrNull { loc ->
                currentSnap != null &&
                    loc.name.equals(currentSnap.locationName, ignoreCase = true) &&
                    loc.region.equals(currentSnap.region, ignoreCase = true)
            } ?: savedLocations.firstOrNull { loc ->
                currentSnap != null && loc.name.equals(currentSnap.locationName, ignoreCase = true)
            } ?: savedLocations.firstOrNull()
                ?: if (locationMode == LocationMode.AUTOMATIC) {
                    runCatching {
                        DeviceLocationProvider(applicationContext).getCurrentLocation(hasLocationPermission = hasLocationPermission)
                    }.getOrNull()?.also { resolved ->
                        WeatherPreferences.saveLocations(applicationContext, listOf(resolved))
                    }
                } else {
                    null
                }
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
        } else if (refreshedAppSnap != null) {
            WeatherPreferences.saveWidgetSnapshot(applicationContext, refreshedAppSnap)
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
    private const val UNIQUE_IMMEDIATE_WORK_NAME = "horizon_weather_immediate_refresh"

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

    fun enqueueImmediateRefresh(context: Context, force: Boolean = false) {
        if (!force && !WeatherPreferences.isSnapshotStale(context)) return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<WeatherRefreshWorker>()
            .setConstraints(constraints)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_IMMEDIATE_WORK_NAME,
            if (force) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }
}
