package com.horizon.weather.widget

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Shared fast background weather refresher used both by WorkManager and directly
 * inside AppWidgetProvider / BroadcastReceiver goAsync() windows so Pixel Doze
 * or JobScheduler throttling cannot leave widgets stuck on stale weather.
 */
object WeatherBackgroundUpdater {

    /**
     * Fetches fresh weather for the active app location and any pinned widget location,
     * persists both snapshots (notifying HorizonWeatherContentProvider), and redraws
     * all placed widgets. Returns true if all required network fetches succeeded.
     */
    suspend fun refreshNow(context: Context): Boolean {
        val appCtx = context.applicationContext
        val repo = OpenMeteoRepository()
        val pinnedWidgetLoc = WeatherPreferences.loadWidgetLocation(appCtx)
        val savedLocations = WeatherPreferences.loadLocations(appCtx)
        val currentSnap = WeatherPreferences.loadSnapshotOrNull(appCtx)
        val locationMode = WeatherPreferences.loadLocationMode(appCtx)

        val hasForegroundLoc =
            ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasBackgroundLoc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(appCtx, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
        } else {
            hasForegroundLoc
        }

        // Only request an active background GPS fix when Android actually grants background location.
        // Without ACCESS_BACKGROUND_LOCATION, active fixes are rejected by AppOps on Android 10-16
        // and would otherwise stall for 8s or fall back to an inaccurate ISP IP city.
        val liveDetected = if (locationMode == LocationMode.AUTOMATIC && hasBackgroundLoc) {
            withTimeoutOrNull(4500L) {
                runCatching {
                    DeviceLocationProvider(appCtx).getCurrentLocation(hasLocationPermission = true)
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
                WeatherPreferences.saveLocations(appCtx, savedLocations + liveDetected)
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
                ?: if (locationMode == LocationMode.AUTOMATIC && hasForegroundLoc) {
                    withTimeoutOrNull(4000L) {
                        runCatching {
                            DeviceLocationProvider(appCtx).getCurrentLocation(hasLocationPermission = true)
                        }.getOrNull()
                    }?.also { resolved ->
                        WeatherPreferences.saveLocations(appCtx, listOf(resolved))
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
                    WeatherPreferences.saveSnapshot(appCtx, fresh)
                }
                .onFailure {
                    anyFetchFailed = true
                }
        }

        // Keep pinned widget location or follow-app widget snapshot in sync
        if (pinnedWidgetLoc != null) {
            val sameAsApp = appTarget != null &&
                pinnedWidgetLoc.name.equals(appTarget.name, ignoreCase = true) &&
                pinnedWidgetLoc.region.equals(appTarget.region, ignoreCase = true)
            val appSnap = refreshedAppSnap
            if (sameAsApp && appSnap != null) {
                WeatherPreferences.saveWidgetSnapshot(appCtx, appSnap)
            } else {
                runCatching { repo.fetchForecast(pinnedWidgetLoc) }
                    .onSuccess { freshWidget ->
                        WeatherPreferences.saveWidgetSnapshot(appCtx, freshWidget)
                    }
                    .onFailure {
                        anyFetchFailed = true
                    }
            }
        } else if (refreshedAppSnap != null) {
            WeatherPreferences.saveWidgetSnapshot(appCtx, refreshedAppSnap)
        }

        updateAllHorizonWidgets(appCtx)
        WeatherNotificationHelper.maybeNotify(appCtx, refreshedAppSnap)
        return !anyFetchFailed
    }
}

class WeatherRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ok = WeatherBackgroundUpdater.refreshNow(applicationContext)
        return if (!ok && runAttemptCount < 3) {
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

class MorningSummaryWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!WeatherPreferences.loadMorningSummaryEnabled(applicationContext)) {
            return Result.success()
        }
        // Fetch fresh forecast if possible so the morning summary reflects today's latest data
        runCatching { WeatherBackgroundUpdater.refreshNow(applicationContext) }
        val snap = WeatherPreferences.loadSnapshotOrNull(applicationContext)
        WeatherNotificationHelper.showMorningSummary(applicationContext, snap)
        // Schedule tomorrow's morning summary
        MorningSummaryScheduler.schedule(applicationContext, forTomorrow = true)
        return Result.success()
    }
}

object MorningSummaryScheduler {
    private const val UNIQUE_MORNING_WORK_NAME = "horizon_morning_summary_daily"

    fun schedule(context: Context, forTomorrow: Boolean = false) {
        val wm = WorkManager.getInstance(context)
        if (!WeatherPreferences.loadMorningSummaryEnabled(context)) {
            wm.cancelUniqueWork(UNIQUE_MORNING_WORK_NAME)
            return
        }
        val hour = WeatherPreferences.loadMorningSummaryHour(context)
        val minute = WeatherPreferences.loadMorningSummaryMinute(context)

        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (forTomorrow || timeInMillis <= now.timeInMillis + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val delayMs = (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)

        val request = OneTimeWorkRequestBuilder<MorningSummaryWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()

        wm.enqueueUniqueWork(
            UNIQUE_MORNING_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_MORNING_WORK_NAME)
    }
}
