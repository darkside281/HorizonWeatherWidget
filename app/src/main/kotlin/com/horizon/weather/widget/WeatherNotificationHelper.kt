package com.horizon.weather.widget

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.horizon.weather.MainActivity
import com.horizon.weather.R
import com.horizon.weather.data.WeatherPreferences
import com.horizon.weather.model.WeatherSnapshot

object WeatherNotificationHelper {
    private const val CHANNEL_ID = "horizon_weather_alerts"
    private const val NOTIF_ID = 4001
    private const val COOLDOWN_MS = 3L * 60L * 60L * 1000L // 3 hours

    fun maybeNotify(context: Context, snapshot: WeatherSnapshot?) {
        if (snapshot == null) return
        if (!WeatherPreferences.loadAlertNotificationsEnabled(context)) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val (title, body, dedupeKey) = when {
            snapshot.alert != null -> Triple(
                "${snapshot.alert.title} — ${snapshot.locationName}",
                snapshot.alert.description,
                "alert:${snapshot.locationName}:${snapshot.alert.title}",
            )
            else -> {
                val nextHour = snapshot.hourly.getOrNull(1)
                if (nextHour != null && nextHour.precipChance >= 60 && nextHour.precipMm >= 0.3f) {
                    Triple(
                        "Rain starting soon in ${snapshot.locationName}",
                        "${nextHour.precipChance}% chance of rain around ${nextHour.timeLabel}.",
                        "rain:${snapshot.locationName}",
                    )
                } else {
                    return
                }
            }
        }

        val (lastKey, lastTime) = WeatherPreferences.loadLastNotification(context)
        val now = System.currentTimeMillis()
        if (lastKey == dedupeKey && (now - lastTime) < COOLDOWN_MS) return

        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            401,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_wx_rain)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID, notification)
            WeatherPreferences.saveLastNotification(context, dedupeKey, now)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Weather & Rain Alerts",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Severe weather warnings and rain starting soon notifications"
            }
            mgr.createNotificationChannel(channel)
        }
    }
}
