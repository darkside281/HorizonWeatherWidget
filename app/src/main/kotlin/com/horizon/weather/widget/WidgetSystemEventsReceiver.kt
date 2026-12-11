package com.horizon.weather.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Keeps all Horizon Weather widgets synchronized across device reboots,
 * midnight date rollovers, timezone/clock changes, and widget tap-to-refresh.
 */
class WidgetSystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == ACTION_REFRESH_WIDGET) {
            WidgetRefreshScheduler.enqueueImmediateRefresh(context.applicationContext, force = true)
            return
        }
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            val pendingResult = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (action == Intent.ACTION_BOOT_COMPLETED) {
                        WidgetRefreshScheduler.schedule(appCtx)
                    }
                    updateAllHorizonWidgets(appCtx)
                    WidgetRefreshScheduler.enqueueImmediateRefresh(appCtx, force = action == Intent.ACTION_DATE_CHANGED)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.horizon.weather.ACTION_REFRESH_WIDGET"
    }
}
