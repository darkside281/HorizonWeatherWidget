package com.horizon.weather.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps all Horizon Weather widgets synchronized across device reboots,
 * app updates, midnight date rollovers, timezone/clock changes, and widget tap-to-refresh.
 * Uses direct goAsync() fetches so Pixel Doze / JobScheduler delays cannot leave widgets stale.
 */
class WidgetSystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val isRefreshTap = action == ACTION_REFRESH_WIDGET
        val isSystemEvent = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED

        if (!isRefreshTap && !isSystemEvent) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    WidgetRefreshScheduler.schedule(appCtx, policy = ExistingPeriodicWorkPolicy.KEEP)
                }
                val fetchedOk = withTimeoutOrNull(8000L) {
                    runCatching { WeatherBackgroundUpdater.refreshNow(appCtx) }.getOrDefault(false)
                } ?: false
                if (!fetchedOk) {
                    // Always redraw cached views & schedule a WorkManager retry when network is momentarily unavailable
                    updateAllHorizonWidgets(appCtx)
                    WidgetRefreshScheduler.enqueueImmediateRefresh(appCtx, force = true)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.horizon.weather.ACTION_REFRESH_WIDGET"
    }
}
