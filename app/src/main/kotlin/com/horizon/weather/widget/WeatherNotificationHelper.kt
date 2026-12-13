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
import com.horizon.weather.model.AlertSeverity
import com.horizon.weather.model.WeatherSnapshot

object WeatherNotificationHelper {
    private const val CHANNEL_MAJOR = "horizon_major_warnings"
    private const val CHANNEL_EVERYDAY = "horizon_everyday_alerts"
    private const val NOTIF_ID_MAJOR = 4001
    private const val NOTIF_ID_EVERYDAY = 4002
    private const val COOLDOWN_MS = 3L * 60L * 60L * 1000L // 3 hours

    fun maybeNotify(context: Context, snapshot: WeatherSnapshot?) {
        if (snapshot == null) return
        val majorEnabled = WeatherPreferences.loadMajorWarningsEnabled(context)
        val everydayEnabled = WeatherPreferences.loadEverydayAlertsEnabled(context)
        if (!majorEnabled && !everydayEnabled) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val alert = snapshot.alert
        val isMajorAlert = alert != null && (
            alert.severity == AlertSeverity.AMBER ||
                alert.severity == AlertSeverity.RED ||
                alert.title.contains("Heavy Rain", ignoreCase = true)
            )

        data class NotifPayload(
            val title: String,
            val body: String,
            val dedupeKey: String,
            val isMajor: Boolean,
        )

        val payload: NotifPayload = when {
            alert != null && isMajorAlert && majorEnabled -> NotifPayload(
                title = "${alert.title} — ${snapshot.locationName}",
                body = alert.description,
                dedupeKey = "major:${snapshot.locationName}:${alert.title}",
                isMajor = true,
            )
            alert != null && !isMajorAlert && everydayEnabled -> NotifPayload(
                title = "${alert.title} — ${snapshot.locationName}",
                body = alert.description,
                dedupeKey = "everyday:${snapshot.locationName}:${alert.title}",
                isMajor = false,
            )
            everydayEnabled -> {
                val nextHour = snapshot.hourly.firstOrNull { !it.isSunrise && !it.isSunset && it.timeLabel != "Now" }
                    ?: snapshot.hourly.getOrNull(1)
                if (nextHour != null && nextHour.precipChance >= 60 && nextHour.precipMm >= 0.3f) {
                    NotifPayload(
                        title = "Rain starting soon in ${snapshot.locationName}",
                        body = "${nextHour.precipChance}% chance of rain around ${nextHour.timeLabel}.",
                        dedupeKey = "rain:${snapshot.locationName}",
                        isMajor = false,
                    )
                } else {
                    return
                }
            }
            else -> return
        }

        val (lastKey, lastTime) = WeatherPreferences.loadLastNotification(context)
        val now = System.currentTimeMillis()
        if (lastKey == payload.dedupeKey && (now - lastTime) < COOLDOWN_MS) return

        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            if (payload.isMajor) 401 else 402,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = if (payload.isMajor) CHANNEL_MAJOR else CHANNEL_EVERYDAY
        val priority = if (payload.isMajor) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
        val iconRes = if (payload.isMajor) R.drawable.ic_wx_storm else R.drawable.ic_wx_rain

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(iconRes)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            val notifId = if (payload.isMajor) NOTIF_ID_MAJOR else NOTIF_ID_EVERYDAY
            NotificationManagerCompat.from(context).notify(notifId, notification)
            WeatherPreferences.saveLastNotification(context, payload.dedupeKey, now)
        }
    }

    private fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val majorChannel = NotificationChannel(
                CHANNEL_MAJOR,
                "Major Weather Warnings",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Severe weather warnings: storms, high winds, heavy rain, snow, hail & ice"
            }
            val everydayChannel = NotificationChannel(
                CHANNEL_EVERYDAY,
                "Everyday Rain & Frost Alerts",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Quiet alerts for rain starting soon, frost & fog"
            }
            mgr.createNotificationChannel(majorChannel)
            mgr.createNotificationChannel(everydayChannel)
        }
    }
}
