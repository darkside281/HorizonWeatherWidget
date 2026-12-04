package com.horizon.weather.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Keeps all Horizon Weather widgets synchronized across device reboots,
 * midnight date rollovers, and timezone/clock changes.
 */
class WidgetSystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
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
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
