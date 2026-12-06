package com.horizon.weather.data

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.horizon.weather.model.formatTemp

/**
 * Read-only local ContentProvider that exposes the latest cached Horizon Weather snapshot
 * to companion apps (such as Horizon Phone Launcher) without requiring those apps to hold
 * network or location permissions.
 */
class HorizonWeatherContentProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.horizon.weather.provider"
        val URI_CURRENT: Uri = Uri.parse("content://$AUTHORITY/current")

        val COLUMNS = arrayOf(
            "location_name",
            "temp_display",
            "temp_c",
            "high_display",
            "low_display",
            "feels_like_display",
            "condition_code",
            "condition_label",
            "condition_short",
            "is_day",
            "unit_symbol",
        )

        fun notifyUpdated(context: Context) {
            runCatching {
                context.contentResolver.notifyChange(URI_CURRENT, null)
            }
        }
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val ctx = context ?: return null
        val snapshot = WeatherPreferences.loadWidgetSnapshot(ctx)
        val unit = WeatherPreferences.loadTempUnit(ctx)
        val cursor = MatrixCursor(COLUMNS, 1)
        cursor.addRow(
            arrayOf<Any>(
                snapshot.locationName,
                "${snapshot.tempC.formatTemp(unit)}${unit.symbol}",
                snapshot.tempC,
                "${snapshot.highC.formatTemp(unit)}°",
                "${snapshot.lowC.formatTemp(unit)}°",
                "${snapshot.feelsLikeC.formatTemp(unit)}${unit.symbol}",
                snapshot.condition.name,
                snapshot.condition.label,
                snapshot.condition.shortLabel,
                if (snapshot.isDay) 1 else 0,
                unit.symbol,
            ),
        )
        cursor.setNotificationUri(ctx.contentResolver, URI_CURRENT)
        return cursor
    }

    override fun getType(uri: Uri): String = "vnd.android.cursor.item/vnd.$AUTHORITY.current"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
