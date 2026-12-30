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
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object WeatherNotificationHelper {
    private const val CHANNEL_MAJOR = "horizon_major_warnings"
    private const val CHANNEL_EVERYDAY = "horizon_everyday_alerts"
    private const val CHANNEL_MORNING = "horizon_morning_summary"
    private const val NOTIF_ID_MAJOR = 4001
    private const val NOTIF_ID_EVERYDAY = 4002
    private const val NOTIF_ID_MORNING = 4003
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

    fun showMorningSummary(context: Context, snapshot: WeatherSnapshot?) {
        if (snapshot == null) return
        if (!WeatherPreferences.loadMorningSummaryEnabled(context)) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (WeatherPreferences.loadLastMorningSummaryDay(context) == todayKey) return

        val unit = WeatherPreferences.loadTempUnit(context)
        fun fmtTemp(c: Int): String {
            val v = if (unit == TempUnit.FAHRENHEIT) (c * 9.0 / 5.0 + 32.0).roundToInt() else c
            val sym = if (unit == TempUnit.FAHRENHEIT) "°F" else "°C"
            return "$v$sym"
        }

        val today = snapshot.daily.firstOrNull()
        val highC = today?.highC ?: snapshot.highC
        val lowC = today?.lowC ?: snapshot.lowC
        val conditionLabel = today?.condition?.label ?: snapshot.condition.label

        val todayHours = snapshot.hourly.filter { it.dayOffset == 0 && !it.isSunrise && !it.isSunset }
        val firstWetHour = todayHours.firstOrNull { it.precipChance >= 45 || it.precipMm >= 0.3f }
        val maxRainChance = todayHours.maxOfOrNull { it.precipChance } ?: today?.precipChance ?: 0

        val rainLine = when {
            firstWetHour != null -> "Rain likely around ${firstWetHour.timeLabel} (${maxRainChance}% max) — grab an umbrella."
            maxRainChance >= 25 -> "Slight chance of a shower ($maxRainChance%) later today."
            else -> "Looking mostly dry today — no umbrella needed."
        }

        val coatLine = when {
            highC <= 7 -> "Chilly day ahead — wrap up warm."
            highC <= 14 -> "Cool out — a jacket or coat will be handy."
            highC <= 21 -> "Mild and comfortable temperatures."
            else -> "Warm day ahead — dress light."
        }

        val title = "Good morning — ${snapshot.locationName}: ${fmtTemp(highC)} / ${fmtTemp(lowC)}"
        val body = "$conditionLabel. $rainLine $coatLine"

        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            403,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_MORNING)
            .setSmallIcon(R.drawable.ic_wx_sunny)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_MORNING, notification)
            WeatherPreferences.saveLastMorningSummaryDay(context, todayKey)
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
            val morningChannel = NotificationChannel(
                CHANNEL_MORNING,
                "Daily Morning Summary",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Your optional daily morning forecast with high, low & rain timing"
            }
            mgr.createNotificationChannel(majorChannel)
            mgr.createNotificationChannel(everydayChannel)
            mgr.createNotificationChannel(morningChannel)
        }
    }
}
