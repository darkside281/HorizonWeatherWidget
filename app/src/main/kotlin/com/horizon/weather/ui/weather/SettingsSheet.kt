package com.horizon.weather.ui.weather

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.horizon.weather.R
import com.horizon.weather.data.GitHubUpdateChecker
import com.horizon.weather.data.LocationMode
import com.horizon.weather.data.UpdateCheckResult
import com.horizon.weather.data.UpdateDownloadState
import com.horizon.weather.model.HolidayCategory
import com.horizon.weather.model.SavedLocation
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.WindUnit
import com.horizon.weather.model.formatTemp
import com.horizon.weather.model.formatWind
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Composable
fun TabbedSettingsSheet(
    snapshot: WeatherSnapshot,
    locationMode: LocationMode,
    widgetLocation: SavedLocation?,
    refreshIntervalMinutes: Int,
    seasonalDecorEnabled: Boolean,
    fullScreenWeatherEffects: Boolean = false,
    enabledHolidayCategories: Set<HolidayCategory>,
    alertNotificationsEnabled: Boolean,
    majorWarningsEnabled: Boolean = alertNotificationsEnabled,
    everydayAlertsEnabled: Boolean = alertNotificationsEnabled,
    devAnimationBarEnabled: Boolean,
    widgetShowClock: Boolean,
    widgetTextScale: Float,
    widgetBgAlpha: Float,
    unit: TempUnit,
    windUnit: WindUnit,
    savedLocations: List<SavedLocation>,
    selectedIndex: Int,
    onSelectLocationMode: (LocationMode) -> Unit,
    onSelectWidgetLocation: (SavedLocation?) -> Unit,
    onSelectRefreshInterval: (Int) -> Unit,
    onToggleSeasonalDecor: () -> Unit,
    onToggleFullScreenWeatherEffects: () -> Unit = {},
    onToggleHolidayCategory: (HolidayCategory) -> Unit,
    onToggleAlertNotifications: () -> Unit,
    onToggleMajorWarnings: () -> Unit = onToggleAlertNotifications,
    onToggleEverydayAlerts: () -> Unit = onToggleAlertNotifications,
    onToggleDevAnimationBar: () -> Unit,
    onToggleWidgetShowClock: () -> Unit,
    onSetWidgetTextScale: (Float) -> Unit,
    onSetWidgetBgAlpha: (Float) -> Unit,
    onOpenManualInput: () -> Unit,
    onToggleUnit: () -> Unit,
    onSelectWindUnit: (WindUnit) -> Unit,
    onPickSavedLocation: (Int) -> Unit,
    onRemoveSavedLocation: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("General", "Widgets", "Scene", "About")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF101B30),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.78f)
                .heightIn(max = 660.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Settings",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close settings",
                            tint = Color.White,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 4-Pill Tab Bar: General | Widgets | Scene | About
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val selected = activeTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (selected) Color(0xFF39C4F0) else Color.Transparent)
                                .clickable { activeTab = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color(0xFF07182E) else Color.White.copy(alpha = 0.80f),
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tab Body (fills remaining space so sheet height never jumps between tabs)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    when (activeTab) {
                        0 -> GeneralSettingsTab(
                            locationMode = locationMode,
                            unit = unit,
                            windUnit = windUnit,
                            majorWarningsEnabled = majorWarningsEnabled,
                            everydayAlertsEnabled = everydayAlertsEnabled,
                            savedLocations = savedLocations,
                            selectedIndex = selectedIndex,
                            onSelectLocationMode = onSelectLocationMode,
                            onOpenManualInput = onOpenManualInput,
                            onToggleUnit = onToggleUnit,
                            onSelectWindUnit = onSelectWindUnit,
                            onToggleMajorWarnings = onToggleMajorWarnings,
                            onToggleEverydayAlerts = onToggleEverydayAlerts,
                            onPickSavedLocation = onPickSavedLocation,
                            onRemoveSavedLocation = onRemoveSavedLocation,
                            onDismiss = onDismiss,
                        )
                        1 -> WidgetsSettingsTab(
                            snapshot = snapshot,
                            unit = unit,
                            windUnit = windUnit,
                            widgetLocation = widgetLocation,
                            savedLocations = savedLocations,
                            widgetShowClock = widgetShowClock,
                            widgetTextScale = widgetTextScale,
                            widgetBgAlpha = widgetBgAlpha,
                            refreshIntervalMinutes = refreshIntervalMinutes,
                            onToggleWidgetShowClock = onToggleWidgetShowClock,
                            onSetWidgetTextScale = onSetWidgetTextScale,
                            onSetWidgetBgAlpha = onSetWidgetBgAlpha,
                            onSelectRefreshInterval = onSelectRefreshInterval,
                            onSelectWidgetLocation = onSelectWidgetLocation,
                        )
                        2 -> SceneSettingsTab(
                            seasonalDecorEnabled = seasonalDecorEnabled,
                            fullScreenWeatherEffects = fullScreenWeatherEffects,
                            enabledHolidayCategories = enabledHolidayCategories,
                            devAnimationBarEnabled = devAnimationBarEnabled,
                            onToggleSeasonalDecor = onToggleSeasonalDecor,
                            onToggleFullScreenWeatherEffects = onToggleFullScreenWeatherEffects,
                            onToggleHolidayCategory = onToggleHolidayCategory,
                            onToggleDevAnimationBar = onToggleDevAnimationBar,
                        )
                        3 -> AboutSettingsTab()
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneralSettingsTab(
    locationMode: LocationMode,
    unit: TempUnit,
    windUnit: WindUnit,
    majorWarningsEnabled: Boolean,
    everydayAlertsEnabled: Boolean,
    savedLocations: List<SavedLocation>,
    selectedIndex: Int,
    onSelectLocationMode: (LocationMode) -> Unit,
    onOpenManualInput: () -> Unit,
    onToggleUnit: () -> Unit,
    onSelectWindUnit: (WindUnit) -> Unit,
    onToggleMajorWarnings: () -> Unit,
    onToggleEverydayAlerts: () -> Unit,
    onPickSavedLocation: (Int) -> Unit,
    onRemoveSavedLocation: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsSectionLabel("Location Source")
    Spacer(modifier = Modifier.height(8.dp))

    SettingsModeCard(
        title = "Automatic GPS",
        subtitle = "Detect your local town automatically",
        icon = Icons.Rounded.MyLocation,
        selected = locationMode == LocationMode.AUTOMATIC,
        onClick = {
            onSelectLocationMode(LocationMode.AUTOMATIC)
            onDismiss()
        },
    )
    Spacer(modifier = Modifier.height(8.dp))
    SettingsModeCard(
        title = "Manual Search",
        subtitle = "Search by town, postcode, or lat, lon",
        icon = Icons.Rounded.EditLocationAlt,
        selected = locationMode == LocationMode.MANUAL,
        onClick = {
            onSelectLocationMode(LocationMode.MANUAL)
            onOpenManualInput()
        },
    )

    Spacer(modifier = Modifier.height(16.dp))
    SettingsSectionLabel("Units & Notifications")
    Spacer(modifier = Modifier.height(8.dp))

    SettingsPillRow(
        label = "Temperature",
        pillText = if (unit == TempUnit.CELSIUS) "Celsius (°C)" else "Fahrenheit (°F)",
        onClick = onToggleUnit,
    )
    Spacer(modifier = Modifier.height(8.dp))
    SettingsPillRow(
        label = "Wind & Distance",
        pillText = if (windUnit == WindUnit.KMH) "km/h & km" else "mph & miles",
        onClick = { onSelectWindUnit(if (windUnit == WindUnit.KMH) WindUnit.MPH else WindUnit.KMH) },
    )
    Spacer(modifier = Modifier.height(8.dp))
    SettingsSwitchRow(
        title = "Major Weather Warnings",
        subtitle = "Storms, high winds, heavy rain, snow, hail & ice",
        checked = majorWarningsEnabled,
        onToggle = onToggleMajorWarnings,
    )
    Spacer(modifier = Modifier.height(8.dp))
    SettingsSwitchRow(
        title = "Everyday Rain & Frost Alerts",
        subtitle = "Quiet heads-up for rain starting soon, frost & fog",
        checked = everydayAlertsEnabled,
        onToggle = onToggleEverydayAlerts,
    )

    if (savedLocations.isNotEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))
        SettingsSectionLabel("Saved Locations (${savedLocations.size})")
        Spacer(modifier = Modifier.height(8.dp))

        savedLocations.forEachIndexed { idx, loc ->
            val isSelected = idx == selectedIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) Color(0x2E39C4F0) else Color.White.copy(alpha = 0.06f))
                    .clickable { onPickSavedLocation(idx) }
                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = loc.name,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (loc.region.isNotBlank()) {
                        Text(
                            text = loc.region,
                            color = Color.White.copy(alpha = 0.60f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = { onRemoveSavedLocation(idx) },
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove ${loc.name}",
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetsSettingsTab(
    snapshot: WeatherSnapshot,
    unit: TempUnit,
    windUnit: WindUnit,
    widgetLocation: SavedLocation?,
    savedLocations: List<SavedLocation>,
    widgetShowClock: Boolean,
    widgetTextScale: Float,
    widgetBgAlpha: Float,
    refreshIntervalMinutes: Int,
    onToggleWidgetShowClock: () -> Unit,
    onSetWidgetTextScale: (Float) -> Unit,
    onSetWidgetBgAlpha: (Float) -> Unit,
    onSelectRefreshInterval: (Int) -> Unit,
    onSelectWidgetLocation: (SavedLocation?) -> Unit,
) {
    // Live Interactive Widget Preview Card!
    val previewCity = widgetLocation?.name ?: snapshot.locationName
    val nowTime = remember {
        LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1D3557), Color(0xFF2B4C7E), Color(0xFF12233E))
                )
            )
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0B131C).copy(alpha = widgetBgAlpha))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (widgetShowClock) {
                    Text(
                        text = nowTime,
                        color = Color.White,
                        fontSize = (22f * widgetTextScale).coerceIn(16f, 28f).sp,
                        fontWeight = FontWeight.Light,
                        maxLines = 1,
                    )
                }
                Text(
                    text = "➤ $previewCity",
                    color = Color.White,
                    fontSize = (13f * widgetTextScale).coerceIn(11f, 17f).sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${snapshot.condition.label} • ${snapshot.windKmh.formatWind(windUnit)} ${windUnit.speedLabel}",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = (11f * widgetTextScale).coerceIn(9f, 14f).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                WeatherGlyph(condition = snapshot.condition, size = 28.dp)
                Text(
                    text = "${snapshot.tempC.formatTemp(unit)}°",
                    color = Color.White,
                    fontSize = (24f * widgetTextScale).coerceIn(18f, 30f).sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    SettingsSwitchRow(
        title = "Show Clock on Widgets",
        subtitle = "Hide clock for pure weather widgets",
        checked = widgetShowClock,
        onToggle = onToggleWidgetShowClock,
    )

    Spacer(modifier = Modifier.height(10.dp))

    SettingsSegmentedCard(
        title = "Widget Font Size",
        options = listOf(0.85f to "Small", 1.0f to "Normal", 1.15f to "Large", 1.30f to "XL"),
        selectedMatch = { abs(widgetTextScale - it) < 0.05f },
        onSelect = onSetWidgetTextScale,
    )

    Spacer(modifier = Modifier.height(10.dp))

    SettingsSegmentedCard(
        title = "Transparent Widget Backdrop",
        options = listOf(0f to "0%", 0.25f to "25%", 0.50f to "50%", 0.75f to "75%"),
        selectedMatch = { abs(widgetBgAlpha - it) < 0.05f },
        onSelect = onSetWidgetBgAlpha,
    )

    Spacer(modifier = Modifier.height(10.dp))

    SettingsSegmentedCard(
        title = "Auto-Refresh Interval",
        options = listOf(15 to "15m", 30 to "30m", 60 to "1h", 0 to "Off"),
        selectedMatch = { refreshIntervalMinutes == it },
        onSelect = onSelectRefreshInterval,
    )

    val widgetCtx = LocalContext.current
    val isBatteryUnrestricted = remember(widgetCtx) {
        val pm = widgetCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(widgetCtx.packageName) ?: true
    }
    if (!isBatteryUnrestricted) {
        Spacer(modifier = Modifier.height(10.dp))
        SettingsSelectRow(
            title = "Allow Unrestricted Background",
            subtitle = "Prevents Pixel Doze from pausing widget updates — tap to open Battery settings",
            selected = false,
            onClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", widgetCtx.packageName, null)
                }
                runCatching { widgetCtx.startActivity(intent) }
            },
        )
    }

    Spacer(modifier = Modifier.height(14.dp))
    SettingsSectionLabel("Widget Weather Location")
    Spacer(modifier = Modifier.height(8.dp))

    val followApp = widgetLocation == null
    SettingsSelectRow(
        title = "Follow App Location",
        subtitle = "Sync widgets with active city",
        selected = followApp,
        onClick = { onSelectWidgetLocation(null) },
    )
    savedLocations.forEach { loc ->
        val pinned = widgetLocation != null &&
            widgetLocation.name.equals(loc.name, ignoreCase = true) &&
            widgetLocation.region.equals(loc.region, ignoreCase = true)
        SettingsSelectRow(
            title = loc.name,
            subtitle = loc.region.ifBlank { "Pinned city" },
            selected = pinned,
            onClick = { onSelectWidgetLocation(loc) },
        )
    }
}

@Composable
private fun SceneSettingsTab(
    seasonalDecorEnabled: Boolean,
    fullScreenWeatherEffects: Boolean,
    enabledHolidayCategories: Set<HolidayCategory>,
    devAnimationBarEnabled: Boolean,
    onToggleSeasonalDecor: () -> Unit,
    onToggleFullScreenWeatherEffects: () -> Unit,
    onToggleHolidayCategory: (HolidayCategory) -> Unit,
    onToggleDevAnimationBar: () -> Unit,
) {
    SettingsSectionLabel("Living World Scene")
    Spacer(modifier = Modifier.height(8.dp))

    SettingsSwitchRow(
        title = "Full-Screen Weather Effects",
        subtitle = "Let rain, snow, sleet & hail fall across the whole screen (off keeps effects in the sky)",
        checked = fullScreenWeatherEffects,
        onToggle = onToggleFullScreenWeatherEffects,
    )
    Spacer(modifier = Modifier.height(8.dp))

    SettingsSwitchRow(
        title = "Seasonal & Holiday Scenes",
        subtitle = "Automatically celebrate holidays and seasonal moments in the alpine landscape",
        checked = seasonalDecorEnabled,
        onToggle = onToggleSeasonalDecor,
    )

    if (seasonalDecorEnabled) {
        Spacer(modifier = Modifier.height(14.dp))
        SettingsSectionLabel("Holidays & Traditions to Show")
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Choose which religious, cultural, and seasonal celebrations appear automatically.",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 11.sp,
            lineHeight = 15.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))

        HolidayCategory.entries.forEach { category ->
            val enabled = category in enabledHolidayCategories
            SettingsSelectRow(
                title = category.label,
                subtitle = category.examples,
                selected = enabled,
                onClick = { onToggleHolidayCategory(category) },
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    SettingsSectionLabel("Developer & Preview")
    Spacer(modifier = Modifier.height(8.dp))

    SettingsSwitchRow(
        title = "Animation Preview Bar",
        subtitle = "Show weather, Day/Night, Wind & all 15 Holiday preview chips on the main screen",
        checked = devAnimationBarEnabled,
        onToggle = onToggleDevAnimationBar,
    )
}

@Composable
private fun AboutSettingsTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.4"
        }.getOrDefault("1.0.4")
    }
    var isChecking by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = R.drawable.ic_horizon_weather_logo),
                contentDescription = "Horizon Weather Logo",
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Horizon Weather",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF2DD4BF), Color(0xFF38BDF8), Color(0xFFE879F9))
                            )
                        )
                        .padding(horizontal = 9.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "v$currentVersion",
                        color = Color(0xFF0A1224),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Live Open-Meteo forecasts, 12 phone & tablet home screen widgets, live moon phases, Windy radar, pollen breakdown, and an animated procedural alpine landscape.",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF39C4F0),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = !isChecking) {
                    isChecking = true
                    scope.launch {
                        updateResult = GitHubUpdateChecker.checkLatestRelease(currentVersion)
                        isChecking = false
                    }
                },
        ) {
            Row(
                modifier = Modifier.padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        color = Color(0xFF07182E),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isChecking) "Checking GitHub..." else "Check for Updates",
                    color = Color(0xFF07182E),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        when (val res = updateResult) {
            is UpdateCheckResult.UpToDate -> {
                val ver = res.currentVersion.removePrefix("v").removePrefix("V")
                Text(
                    text = "You're up to date (v$ver).",
                    color = Color(0xFF69F0AE),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            is UpdateCheckResult.NoReleasesYet -> {
                val ver = res.currentVersion.removePrefix("v").removePrefix("V")
                Text(
                    text = "No releases published yet (v$ver).",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            is UpdateCheckResult.UpdateAvailable -> {
                Spacer(modifier = Modifier.height(10.dp))
                InAppUpdateActionCard(update = res)
            }
            is UpdateCheckResult.Error -> {
                Text(
                    text = res.message,
                    color = Color(0xFFFF8A80),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            null -> Unit
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        color = Color(0xFF7CE8FF).copy(alpha = 0.85f),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun SettingsModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0x2E39C4F0) else Color.White.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp)
        }
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SettingsPillRow(
    label: String,
    pillText: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Surface(
            shape = CircleShape,
            color = Color(0x3339C4F0),
            border = BorderStroke(1.dp, Color(0xFF7CE8FF).copy(alpha = 0.55f)),
        ) {
            Text(
                text = pillText,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF07182E),
                checkedTrackColor = Color(0xFF39C4F0),
            ),
        )
    }
}

@Composable
private fun <T> SettingsSegmentedCard(
    title: String,
    options: List<Pair<T, String>>,
    selectedMatch: (T) -> Boolean,
    onSelect: (T) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(text = title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { (value, label) ->
                val selected = selectedMatch(value)
                Surface(
                    shape = CircleShape,
                    color = if (selected) Color(0xFF39C4F0) else Color.White.copy(alpha = 0.10f),
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable { onSelect(value) },
                ) {
                    Text(
                        text = label,
                        color = if (selected) Color(0xFF07182E) else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSelectRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0x2E39C4F0) else Color.White.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = subtitle, color = Color.White.copy(alpha = 0.60f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun InAppUpdateActionCard(
    update: UpdateCheckResult.UpdateAvailable,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val cleanVersion = update.latestVersion.removePrefix("v").removePrefix("V")
    var downloadState by remember(update.downloadUrl) {
        mutableStateOf<UpdateDownloadState>(UpdateDownloadState.Idle)
    }

    fun startOrPromptInstall(apkFile: java.io.File) {
        if (GitHubUpdateChecker.canInstallPackages(context)) {
            downloadState = UpdateDownloadState.ReadyToInstall(apkFile)
            val launched = GitHubUpdateChecker.launchApkInstaller(context, apkFile)
            if (!launched) {
                downloadState = UpdateDownloadState.Error("Couldn't open the Android installer.")
            }
        } else {
            downloadState = UpdateDownloadState.NeedsInstallPermission(apkFile)
        }
    }

    fun startDownload() {
        if (!update.isApk) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl)))
            }
            return
        }
        downloadState = UpdateDownloadState.Downloading(
            progress = -1f,
            downloadedBytes = 0L,
            totalBytes = update.sizeBytes,
        )
        scope.launch {
            val result = GitHubUpdateChecker.downloadApk(
                context = context,
                downloadUrl = update.downloadUrl,
                versionTag = "v$cleanVersion",
                expectedSizeBytes = update.sizeBytes,
            ) { progress, downloaded, total ->
                downloadState = UpdateDownloadState.Downloading(progress, downloaded, total)
            }
            result.onSuccess { apkFile ->
                startOrPromptInstall(apkFile)
            }.onFailure { err ->
                downloadState = UpdateDownloadState.Error(
                    err.localizedMessage ?: "Download failed. Please try again."
                )
            }
        }
    }

    // If the user just enabled "Allow from this source" and returned, auto-open the installer
    DisposableEffect(lifecycleOwner, downloadState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val current = downloadState
                if (current is UpdateDownloadState.NeedsInstallPermission &&
                    current.apkFile.exists() &&
                    GitHubUpdateChecker.canInstallPackages(context)
                ) {
                    startOrPromptInstall(current.apkFile)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cleanNotes = remember(update.notes) {
        update.notes
            .replace(Regex("(?m)^#{1,6}\\s*"), "")
            .replace("**", "")
            .trim()
    }
    val sizeLabel = remember(update.sizeBytes) {
        GitHubUpdateChecker.formatBytes(update.sizeBytes)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0x2638BDF8),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Update available: v$cleanVersion",
                    color = Color(0xFFFFE082),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (sizeLabel.isNotEmpty()) {
                    Text(
                        text = sizeLabel,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                    )
                }
            }

            if (cleanNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = cleanNotes,
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (val state = downloadState) {
                is UpdateDownloadState.Idle -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF39C4F0),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { startDownload() },
                    ) {
                        Text(
                            text = if (update.isApk) "Download & Install v$cleanVersion" else "Open Release Page",
                            color = Color(0xFF07182E),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                }

                is UpdateDownloadState.Downloading -> {
                    val pct = if (state.progress >= 0f) "${(state.progress * 100).toInt()}%" else ""
                    val dlStr = GitHubUpdateChecker.formatBytes(state.downloadedBytes)
                    val totStr = GitHubUpdateChecker.formatBytes(state.totalBytes)
                    val detail = when {
                        pct.isNotEmpty() && totStr.isNotEmpty() -> "Downloading v$cleanVersion… $pct ($dlStr / $totStr)"
                        dlStr.isNotEmpty() -> "Downloading v$cleanVersion… $dlStr"
                        else -> "Starting download…"
                    }
                    Text(
                        text = detail,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (state.progress >= 0f) {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = Color(0xFF39C4F0),
                            trackColor = Color.White.copy(alpha = 0.16f),
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = Color(0xFF39C4F0),
                            trackColor = Color.White.copy(alpha = 0.16f),
                        )
                    }
                }

                is UpdateDownloadState.NeedsInstallPermission -> {
                    Text(
                        text = "One-time step: allow Horizon Weather to install updates in Android Settings, then come back here — the installer will open automatically.",
                        color = Color(0xFFFFE082),
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFD54F),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                GitHubUpdateChecker.openInstallPermissionSettings(context)
                            },
                    ) {
                        Text(
                            text = "Allow Updates in Settings",
                            color = Color(0xFF07182E),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                }

                is UpdateDownloadState.ReadyToInstall -> {
                    Text(
                        text = "Download complete! Tap below if Android's update prompt didn't open.",
                        color = Color(0xFF69F0AE),
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF69F0AE),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { startOrPromptInstall(state.apkFile) },
                    ) {
                        Text(
                            text = "Install v$cleanVersion Now",
                            color = Color(0xFF07182E),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                }

                is UpdateDownloadState.Error -> {
                    Text(
                        text = state.message,
                        color = Color(0xFFFF8A80),
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF39C4F0),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { startDownload() },
                        ) {
                            Text(
                                text = "Retry",
                                color = Color(0xFF07182E),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 9.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl))
                                        )
                                    }
                                },
                        ) {
                            Text(
                                text = "Open in Browser",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 9.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
