package com.horizon.weather.ui.weather

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.core.content.FileProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.horizon.weather.R
import com.horizon.weather.data.BackupPreview
import com.horizon.weather.data.BackupRestoreScope
import com.horizon.weather.data.GitHubUpdateChecker
import com.horizon.weather.data.LayoutPreset
import com.horizon.weather.data.LocationMode
import com.horizon.weather.data.UpdateCheckResult
import com.horizon.weather.data.UpdateDownloadState
import com.horizon.weather.data.WeatherPreferences
import java.io.File
import com.horizon.weather.model.DetailTileId
import com.horizon.weather.model.HolidayCategory
import com.horizon.weather.model.OutdoorTileId
import com.horizon.weather.model.SavedLocation
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherCardId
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
    cardOrder: List<WeatherCardId> = WeatherCardId.defaultOrder,
    hiddenCards: Set<WeatherCardId> = emptySet(),
    detailTileOrder: List<DetailTileId> = DetailTileId.defaultOrder,
    hiddenDetailTiles: Set<DetailTileId> = emptySet(),
    outdoorTileOrder: List<OutdoorTileId> = OutdoorTileId.defaultOrder,
    hiddenOutdoorTiles: Set<OutdoorTileId> = emptySet(),
    isLayoutLocked: Boolean = true,
    layoutPresets: List<LayoutPreset> = emptyList(),
    enabledHolidayCategories: Set<HolidayCategory>,
    alertNotificationsEnabled: Boolean,
    majorWarningsEnabled: Boolean = alertNotificationsEnabled,
    everydayAlertsEnabled: Boolean = alertNotificationsEnabled,
    morningSummaryEnabled: Boolean = false,
    morningSummaryHour: Int = 7,
    morningSummaryMinute: Int = 30,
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
    onToggleLayoutLocked: () -> Unit = {},
    onToggleCardVisibility: (WeatherCardId) -> Unit = {},
    onMoveCard: (Int, Int) -> Unit = { _, _ -> },
    onToggleDetailTileVisibility: (DetailTileId) -> Unit = {},
    onMoveDetailTile: (Int, Int) -> Unit = { _, _ -> },
    onToggleOutdoorTileVisibility: (OutdoorTileId) -> Unit = {},
    onMoveOutdoorTile: (Int, Int) -> Unit = { _, _ -> },
    onResetCardLayout: () -> Unit = {},
    onSaveLayoutPreset: (String) -> Unit = {},
    onApplyLayoutPreset: (String) -> Unit = {},
    onDeleteLayoutPreset: (String) -> Unit = {},
    onToggleHolidayCategory: (HolidayCategory) -> Unit,
    onToggleAlertNotifications: () -> Unit,
    onToggleMajorWarnings: () -> Unit = onToggleAlertNotifications,
    onToggleEverydayAlerts: () -> Unit = onToggleAlertNotifications,
    onToggleMorningSummary: () -> Unit = {},
    onSetMorningSummaryTime: (Int, Int) -> Unit = { _, _ -> },
    onToggleDevAnimationBar: () -> Unit,
    onToggleWidgetShowClock: () -> Unit,
    onSetWidgetTextScale: (Float) -> Unit,
    onSetWidgetBgAlpha: (Float) -> Unit,
    onOpenManualInput: () -> Unit,
    onToggleUnit: () -> Unit,
    onSelectWindUnit: (WindUnit) -> Unit,
    onPickSavedLocation: (Int) -> Unit,
    onRemoveSavedLocation: (Int) -> Unit,
    onExportBackup: () -> String,
    onInspectBackup: (String) -> Result<BackupPreview>,
    onImportBackup: (String, BackupRestoreScope) -> Result<Unit>,
    onResetAllSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("General", "Layout", "Widgets", "Scene", "About")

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
                                fontSize = 11.sp,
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
                            morningSummaryEnabled = morningSummaryEnabled,
                            morningSummaryHour = morningSummaryHour,
                            morningSummaryMinute = morningSummaryMinute,
                            savedLocations = savedLocations,
                            selectedIndex = selectedIndex,
                            onSelectLocationMode = onSelectLocationMode,
                            onOpenManualInput = onOpenManualInput,
                            onToggleUnit = onToggleUnit,
                            onSelectWindUnit = onSelectWindUnit,
                            onToggleMajorWarnings = onToggleMajorWarnings,
                            onToggleEverydayAlerts = onToggleEverydayAlerts,
                            onToggleMorningSummary = onToggleMorningSummary,
                            onSetMorningSummaryTime = onSetMorningSummaryTime,
                            onPickSavedLocation = onPickSavedLocation,
                            onRemoveSavedLocation = onRemoveSavedLocation,
                            onExportBackup = onExportBackup,
                            onInspectBackup = onInspectBackup,
                            onImportBackup = onImportBackup,
                            onResetAllSettings = onResetAllSettings,
                            onDismiss = onDismiss,
                        )
                        1 -> LayoutSettingsTab(
                            cardOrder = cardOrder,
                            hiddenCards = hiddenCards,
                            detailTileOrder = detailTileOrder,
                            hiddenDetailTiles = hiddenDetailTiles,
                            outdoorTileOrder = outdoorTileOrder,
                            hiddenOutdoorTiles = hiddenOutdoorTiles,
                            isLayoutLocked = isLayoutLocked,
                            layoutPresets = layoutPresets,
                            onToggleLayoutLocked = onToggleLayoutLocked,
                            onToggleCardVisibility = onToggleCardVisibility,
                            onMoveCard = onMoveCard,
                            onToggleDetailTileVisibility = onToggleDetailTileVisibility,
                            onMoveDetailTile = onMoveDetailTile,
                            onToggleOutdoorTileVisibility = onToggleOutdoorTileVisibility,
                            onMoveOutdoorTile = onMoveOutdoorTile,
                            onResetCardLayout = onResetCardLayout,
                            onSaveLayoutPreset = onSaveLayoutPreset,
                            onApplyLayoutPreset = onApplyLayoutPreset,
                            onDeleteLayoutPreset = onDeleteLayoutPreset,
                        )
                        2 -> WidgetsSettingsTab(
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
                        3 -> SceneSettingsTab(
                            seasonalDecorEnabled = seasonalDecorEnabled,
                            fullScreenWeatherEffects = fullScreenWeatherEffects,
                            enabledHolidayCategories = enabledHolidayCategories,
                            devAnimationBarEnabled = devAnimationBarEnabled,
                            onToggleSeasonalDecor = onToggleSeasonalDecor,
                            onToggleFullScreenWeatherEffects = onToggleFullScreenWeatherEffects,
                            onToggleHolidayCategory = onToggleHolidayCategory,
                            onToggleDevAnimationBar = onToggleDevAnimationBar,
                        )
                        4 -> AboutSettingsTab()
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
    morningSummaryEnabled: Boolean,
    morningSummaryHour: Int,
    morningSummaryMinute: Int,
    savedLocations: List<SavedLocation>,
    selectedIndex: Int,
    onSelectLocationMode: (LocationMode) -> Unit,
    onOpenManualInput: () -> Unit,
    onToggleUnit: () -> Unit,
    onSelectWindUnit: (WindUnit) -> Unit,
    onToggleMajorWarnings: () -> Unit,
    onToggleEverydayAlerts: () -> Unit,
    onToggleMorningSummary: () -> Unit,
    onSetMorningSummaryTime: (Int, Int) -> Unit,
    onPickSavedLocation: (Int) -> Unit,
    onRemoveSavedLocation: (Int) -> Unit,
    onExportBackup: () -> String,
    onInspectBackup: (String) -> Result<BackupPreview>,
    onImportBackup: (String, BackupRestoreScope) -> Result<Unit>,
    onResetAllSettings: () -> Unit,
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
    Spacer(modifier = Modifier.height(8.dp))
    SettingsSwitchRow(
        title = "Daily Morning Summary",
        subtitle = if (morningSummaryEnabled) {
            "Daily forecast at ${WeatherPreferences.formatTime12h(morningSummaryHour, morningSummaryMinute)} with high, low & rain timing"
        } else {
            "Optional morning heads-up with today's high, low & umbrella tip"
        },
        checked = morningSummaryEnabled,
        onToggle = onToggleMorningSummary,
    )
    if (morningSummaryEnabled) {
        Spacer(modifier = Modifier.height(6.dp))
        val morningTimes = listOf(
            6 to 30,
            7 to 0,
            7 to 30,
            8 to 0,
            8 to 30,
            9 to 0,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Delivery time",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            morningTimes.chunked(3).forEach { rowTimes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowTimes.forEach { (h, m) ->
                        val selected = h == morningSummaryHour && m == morningSummaryMinute
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) Color(0xFF39C4F0) else Color.White.copy(alpha = 0.09f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSetMorningSummaryTime(h, m) },
                        ) {
                            Text(
                                text = WeatherPreferences.formatTime12h(h, m),
                                color = if (selected) Color(0xFF07182E) else Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // Backup & Restore (uses Android system file picker & FileProvider share — no storage permissions required)
    val context = LocalContext.current
    var backupStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var pendingRestore by remember { mutableStateOf<Pair<String, BackupPreview>?>(null) }
    var showFactoryResetConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val res = runCatching {
                val jsonText = onExportBackup()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open destination file")
            }
            backupStatus = if (res.isSuccess) {
                true to "Backup saved! You can restore it on any device."
            } else {
                false to (res.exceptionOrNull()?.localizedMessage ?: "Couldn't save backup")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val res = runCatching {
                val raw = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: error("Unable to read selected file")
                val preview = onInspectBackup(raw).getOrThrow()
                raw to preview
            }
            if (res.isSuccess) {
                pendingRestore = res.getOrThrow()
                backupStatus = null
            } else {
                backupStatus = false to "Invalid backup file — please pick a Horizon Weather backup (.json)."
            }
        }
    }

    val shareBackup = {
        val res = runCatching {
            val dir = File(context.cacheDir, "backups").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val filename = WeatherPreferences.defaultBackupFilename()
            val file = File(dir, filename)
            file.writeText(onExportBackup(), Charsets.UTF_8)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "Horizon Weather Backup")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share Horizon Weather Backup"))
        }
        if (res.isFailure) {
            backupStatus = false to (res.exceptionOrNull()?.localizedMessage ?: "Couldn't share backup")
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    SettingsSectionLabel("Backup & Restore")
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Export, share between phone & tablet, or restore your layout, saved places & preferences.",
        color = Color.White.copy(alpha = 0.62f),
        fontSize = 11.sp,
        lineHeight = 15.sp,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF39C4F0),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable { exportLauncher.launch(WeatherPreferences.defaultBackupFilename()) },
        ) {
            Text(
                text = "Export",
                color = Color(0xFF07182E),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 10.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0x2E39C4F0),
            border = BorderStroke(1.dp, Color(0xFF39C4F0).copy(alpha = 0.55f)),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable { shareBackup() },
        ) {
            Text(
                text = "Share",
                color = Color(0xFF7CE8FF),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 10.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        ) {
            Text(
                text = "Restore",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 10.dp),
            )
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0x1FFF6B6B),
        border = BorderStroke(1.dp, Color(0x55FF6B6B)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { showFactoryResetConfirm = true },
    ) {
        Text(
            text = "Reset All Settings to Factory Defaults",
            color = Color(0xFFFF9E9E),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 9.dp),
        )
    }
    backupStatus?.let { (ok, msg) ->
        Text(
            text = msg,
            color = if (ok) Color(0xFF69F0AE) else Color(0xFFFF8A80),
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
    }

    pendingRestore?.let { (rawJson, preview) ->
        Dialog(onDismissRequest = { pendingRestore = null }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF101B30),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Restore Backup",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val citySummary = if (preview.cityCount == 0) {
                            "Saved places: None"
                        } else {
                            val names = preview.cityNames.take(3).joinToString(", ")
                            val more = if (preview.cityCount > 3) " +${preview.cityCount - 3} more" else ""
                            "Saved places (${preview.cityCount}): $names$more"
                        }
                        Text(citySummary, color = Color.White.copy(alpha = 0.90f), fontSize = 12.sp)
                        Text(
                            text = "Units: ${preview.tempUnitLabel} · ${preview.windUnitLabel}",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                        )
                        Text(
                            text = "Layout: ${preview.hiddenCardCount} hidden cards · ${preview.presetCount} saved presets",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                        )
                        Text(
                            text = if (preview.morningSummaryEnabled) {
                                "Morning Summary: On (${preview.morningSummaryTimeLabel})"
                            } else {
                                "Morning Summary: Off"
                            },
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                        )
                    }
                    Text(
                        text = "Choose what to restore:",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 11.sp,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF39C4F0),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val r = onImportBackup(rawJson, BackupRestoreScope.EVERYTHING)
                                pendingRestore = null
                                backupStatus = if (r.isSuccess) {
                                    true to "Everything restored from backup!"
                                } else {
                                    false to "Couldn't restore backup."
                                }
                            },
                    ) {
                        Text(
                            text = "Restore Everything",
                            color = Color(0xFF07182E),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val r = onImportBackup(rawJson, BackupRestoreScope.LAYOUT_ONLY)
                                    pendingRestore = null
                                    backupStatus = if (r.isSuccess) {
                                        true to "Custom layout & presets restored!"
                                    } else {
                                        false to "Couldn't restore layout."
                                    }
                                },
                        ) {
                            Text(
                                text = "Layout Only",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val r = onImportBackup(rawJson, BackupRestoreScope.SETTINGS_ONLY)
                                    pendingRestore = null
                                    backupStatus = if (r.isSuccess) {
                                        true to "Settings & saved places restored!"
                                    } else {
                                        false to "Couldn't restore settings."
                                    }
                                },
                        ) {
                            Text(
                                text = "Settings & Cities",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                    }
                    Text(
                        text = "Cancel",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { pendingRestore = null }
                            .padding(vertical = 6.dp),
                    )
                }
            }
        }
    }

    if (showFactoryResetConfirm) {
        Dialog(onDismissRequest = { showFactoryResetConfirm = false }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF101B30),
                border = BorderStroke(1.dp, Color(0x66FF6B6B)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Reset All Settings?",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "This resets your layout, saved presets, saved cities, units, alerts, and widget preferences back to factory defaults. Export a backup first if you'd like to keep them.",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showFactoryResetConfirm = false },
                        ) {
                            Text(
                                text = "Cancel",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFE53935),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onResetAllSettings()
                                    showFactoryResetConfirm = false
                                    backupStatus = true to "All settings reset to factory defaults."
                                },
                        ) {
                            Text(
                                text = "Reset Everything",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }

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
private fun LayoutSettingsTab(
    cardOrder: List<WeatherCardId>,
    hiddenCards: Set<WeatherCardId>,
    detailTileOrder: List<DetailTileId>,
    hiddenDetailTiles: Set<DetailTileId>,
    outdoorTileOrder: List<OutdoorTileId>,
    hiddenOutdoorTiles: Set<OutdoorTileId>,
    isLayoutLocked: Boolean,
    layoutPresets: List<LayoutPreset>,
    onToggleLayoutLocked: () -> Unit,
    onToggleCardVisibility: (WeatherCardId) -> Unit,
    onMoveCard: (Int, Int) -> Unit,
    onToggleDetailTileVisibility: (DetailTileId) -> Unit,
    onMoveDetailTile: (Int, Int) -> Unit,
    onToggleOutdoorTileVisibility: (OutdoorTileId) -> Unit,
    onMoveOutdoorTile: (Int, Int) -> Unit,
    onResetCardLayout: () -> Unit,
    onSaveLayoutPreset: (String) -> Unit,
    onApplyLayoutPreset: (String) -> Unit,
    onDeleteLayoutPreset: (String) -> Unit,
) {
    val density = LocalDensity.current
    val rowStepPx = remember(density) { with(density) { 66.dp.toPx() } }
    val detailStepPx = remember(density) { with(density) { 54.dp.toPx() } }
    var draggedCard by remember { mutableStateOf<WeatherCardId?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val latestOrder by rememberUpdatedState(cardOrder)
    var draggedDetail by remember { mutableStateOf<DetailTileId?>(null) }
    var detailDragOffsetY by remember { mutableFloatStateOf(0f) }
    val latestDetailOrder by rememberUpdatedState(detailTileOrder)
    var draggedOutdoor by remember { mutableStateOf<OutdoorTileId?>(null) }
    var outdoorDragOffsetY by remember { mutableFloatStateOf(0f) }
    val latestOutdoorOrder by rememberUpdatedState(outdoorTileOrder)

    SettingsSectionLabel("Home Screen Cards")
    Spacer(modifier = Modifier.height(8.dp))

    // Lock / Unlock Layout toggle
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isLayoutLocked) Color.White.copy(alpha = 0.08f) else Color(0x2B39C4F0))
            .clickable(onClick = onToggleLayoutLocked)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (isLayoutLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            contentDescription = null,
            tint = if (isLayoutLocked) Color.White.copy(alpha = 0.78f) else Color(0xFF7CE8FF),
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isLayoutLocked) "Layout Locked" else "Layout Unlocked",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (isLayoutLocked) {
                    "Unlock to drag ≡ handles, reorder, or hide tiles"
                } else {
                    "Drag ≡ handles or tap arrows to arrange your tiles"
                },
                color = Color.White.copy(alpha = 0.66f),
                fontSize = 11.sp,
                lineHeight = 15.sp,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = isLayoutLocked,
            onCheckedChange = { onToggleLayoutLocked() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF07182E),
                checkedTrackColor = Color(0xFF39C4F0),
            ),
        )
    }

    // Saved Layout Presets — always accessible so switching presets takes one tap
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }
    var presetStatus by remember { mutableStateOf<String?>(null) }

    Spacer(modifier = Modifier.height(14.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        SettingsSectionLabel("Saved Layout Presets")
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0x2E39C4F0),
            border = BorderStroke(1.dp, Color(0xFF39C4F0).copy(alpha = 0.55f)),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    presetNameInput = ""
                    showSavePresetDialog = true
                },
        ) {
            Text(
                text = "+ Save Current",
                color = Color(0xFF7CE8FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
    if (layoutPresets.isEmpty()) {
        Text(
            text = "Save your favourite tile arrangements (like Everyday, Minimal, or Storm Tracking) to switch between them in one tap.",
            color = Color.White.copy(alpha = 0.58f),
            fontSize = 11.sp,
            lineHeight = 15.sp,
        )
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            layoutPresets.forEach { preset ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .clickable {
                            onApplyLayoutPreset(preset.id)
                            presetStatus = "Switched to \"${preset.name}\""
                        }
                        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.name,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val hiddenN = preset.hiddenCards.size
                        Text(
                            text = if (hiddenN == 0) "All tiles shown · Tap to apply" else "$hiddenN hidden tiles · Tap to apply",
                            color = Color.White.copy(alpha = 0.58f),
                            fontSize = 10.sp,
                        )
                    }
                    IconButton(
                        onClick = {
                            onDeleteLayoutPreset(preset.id)
                            presetStatus = "Deleted \"${preset.name}\""
                        },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Delete ${preset.name}",
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
    presetStatus?.let { msg ->
        Text(
            text = msg,
            color = Color(0xFF69F0AE),
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
    }

    if (showSavePresetDialog) {
        Dialog(onDismissRequest = { showSavePresetDialog = false }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF101B30),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Save Layout Preset",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = presetNameInput,
                        onValueChange = { presetNameInput = it },
                        singleLine = true,
                        placeholder = {
                            Text("e.g. Everyday, Minimal, Storm Tracking", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF39C4F0),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                            cursorColor = Color(0xFF39C4F0),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("Everyday", "Minimal", "Storm").forEach { suggestion ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { presetNameInput = suggestion },
                            ) {
                                Text(
                                    text = suggestion,
                                    color = Color(0xFF7CE8FF),
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 6.dp),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showSavePresetDialog = false },
                        ) {
                            Text(
                                text = "Cancel",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF39C4F0),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    val finalName = presetNameInput.trim().ifBlank { "Custom Layout" }
                                    onSaveLayoutPreset(finalName)
                                    presetStatus = "Saved preset \"$finalName\""
                                    showSavePresetDialog = false
                                },
                        ) {
                            Text(
                                text = "Save Preset",
                                color = Color(0xFF07182E),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (isLayoutLocked) return

    Spacer(modifier = Modifier.height(12.dp))

    val visibleCount = cardOrder.count { it !in hiddenCards }
    SettingsSectionLabel("Tiles ($visibleCount of ${cardOrder.size} visible)")
    Spacer(modifier = Modifier.height(6.dp))

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        cardOrder.forEachIndexed { index, card ->
            val isVisible = card !in hiddenCards
            val isDragging = draggedCard == card
            val canMoveUp = !isLayoutLocked && index > 0
            val canMoveDown = !isLayoutLocked && index < cardOrder.lastIndex

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = when {
                    isDragging -> Color(0xFF1E375C)
                    isVisible -> Color.White.copy(alpha = 0.08f)
                    else -> Color.White.copy(alpha = 0.04f)
                },
                border = if (isDragging) {
                    BorderStroke(1.5.dp, Color(0xFF39C4F0))
                } else {
                    BorderStroke(1.dp, Color.White.copy(alpha = if (isVisible) 0.10f else 0.05f))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        if (isDragging) {
                            translationY = dragOffsetY
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Press-and-drag handle (only active when unlocked)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .pointerInput(card, isLayoutLocked) {
                                if (isLayoutLocked) return@pointerInput
                                detectDragGestures(
                                    onDragStart = {
                                        draggedCard = card
                                        dragOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        draggedCard = null
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggedCard = null
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY += dragAmount.y
                                        val curIdx = latestOrder.indexOf(card)
                                        if (curIdx >= 0) {
                                            if (dragOffsetY > rowStepPx * 0.6f && curIdx < latestOrder.lastIndex) {
                                                onMoveCard(curIdx, curIdx + 1)
                                                dragOffsetY -= rowStepPx
                                            } else if (dragOffsetY < -rowStepPx * 0.6f && curIdx > 0) {
                                                onMoveCard(curIdx, curIdx - 1)
                                                dragOffsetY += rowStepPx
                                            }
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = "Drag to reorder ${card.label}",
                            tint = if (isLayoutLocked) Color.White.copy(alpha = 0.22f) else Color(0xFF7CE8FF),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = card.label,
                            color = Color.White.copy(alpha = if (isVisible) 0.95f else 0.45f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = card.subtitle,
                            color = Color.White.copy(alpha = if (isVisible) 0.58f else 0.32f),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (!isLayoutLocked) {
                        IconButton(
                            onClick = { onMoveCard(index, index - 1) },
                            enabled = canMoveUp,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Move up",
                                tint = if (canMoveUp) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.20f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = { onMoveCard(index, index + 1) },
                            enabled = canMoveDown,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Move down",
                                tint = if (canMoveDown) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.20f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Switch(
                        checked = isVisible,
                        enabled = !isLayoutLocked,
                        onCheckedChange = { onToggleCardVisibility(card) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF07182E),
                            checkedTrackColor = Color(0xFF39C4F0),
                            disabledCheckedThumbColor = Color(0xFF07182E).copy(alpha = 0.6f),
                            disabledCheckedTrackColor = Color(0xFF39C4F0).copy(alpha = 0.38f),
                        ),
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    val visibleDetailCount = detailTileOrder.count { it !in hiddenDetailTiles }
    SettingsSectionLabel("Detail Tiles Grid ($visibleDetailCount of ${detailTileOrder.size} visible)")
    Spacer(modifier = Modifier.height(6.dp))

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        detailTileOrder.forEachIndexed { index, tile ->
            val isVisible = tile !in hiddenDetailTiles
            val isDragging = draggedDetail == tile
            val canMoveUp = !isLayoutLocked && index > 0
            val canMoveDown = !isLayoutLocked && index < detailTileOrder.lastIndex

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = when {
                    isDragging -> Color(0xFF1E375C)
                    isVisible -> Color.White.copy(alpha = 0.08f)
                    else -> Color.White.copy(alpha = 0.04f)
                },
                border = if (isDragging) {
                    BorderStroke(1.5.dp, Color(0xFF39C4F0))
                } else {
                    BorderStroke(1.dp, Color.White.copy(alpha = if (isVisible) 0.10f else 0.05f))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        if (isDragging) {
                            translationY = detailDragOffsetY
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .pointerInput(tile, isLayoutLocked) {
                                if (isLayoutLocked) return@pointerInput
                                detectDragGestures(
                                    onDragStart = {
                                        draggedDetail = tile
                                        detailDragOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        draggedDetail = null
                                        detailDragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggedDetail = null
                                        detailDragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        detailDragOffsetY += dragAmount.y
                                        val curIdx = latestDetailOrder.indexOf(tile)
                                        if (curIdx >= 0) {
                                            if (detailDragOffsetY > detailStepPx * 0.6f && curIdx < latestDetailOrder.lastIndex) {
                                                onMoveDetailTile(curIdx, curIdx + 1)
                                                detailDragOffsetY -= detailStepPx
                                            } else if (detailDragOffsetY < -detailStepPx * 0.6f && curIdx > 0) {
                                                onMoveDetailTile(curIdx, curIdx - 1)
                                                detailDragOffsetY += detailStepPx
                                            }
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = "Drag to reorder ${tile.label}",
                            tint = if (isLayoutLocked) Color.White.copy(alpha = 0.22f) else Color(0xFF7CE8FF),
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = tile.label,
                        color = Color.White.copy(alpha = if (isVisible) 0.95f else 0.45f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )

                    if (!isLayoutLocked) {
                        IconButton(
                            onClick = { onMoveDetailTile(index, index - 1) },
                            enabled = canMoveUp,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Move up",
                                tint = if (canMoveUp) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.20f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = { onMoveDetailTile(index, index + 1) },
                            enabled = canMoveDown,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Move down",
                                tint = if (canMoveDown) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.20f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Switch(
                        checked = isVisible,
                        enabled = !isLayoutLocked,
                        onCheckedChange = { onToggleDetailTileVisibility(tile) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF07182E),
                            checkedTrackColor = Color(0xFF39C4F0),
                            disabledCheckedThumbColor = Color(0xFF07182E).copy(alpha = 0.6f),
                            disabledCheckedTrackColor = Color(0xFF39C4F0).copy(alpha = 0.38f),
                        ),
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    val visibleOutdoorCount = outdoorTileOrder.count { it !in hiddenOutdoorTiles }
    SettingsSectionLabel("Outdoor & Comfort ($visibleOutdoorCount of ${outdoorTileOrder.size} visible)")
    Spacer(modifier = Modifier.height(6.dp))

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        outdoorTileOrder.forEachIndexed { index, tile ->
            val isVisible = tile !in hiddenOutdoorTiles
            val isDragging = draggedOutdoor == tile
            val canMoveUp = index > 0
            val canMoveDown = index < outdoorTileOrder.lastIndex

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = when {
                    isDragging -> Color(0xFF1E375C)
                    isVisible -> Color.White.copy(alpha = 0.08f)
                    else -> Color.White.copy(alpha = 0.04f)
                },
                border = if (isDragging) {
                    BorderStroke(1.5.dp, Color(0xFF39C4F0))
                } else {
                    BorderStroke(1.dp, Color.White.copy(alpha = if (isVisible) 0.10f else 0.05f))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        if (isDragging) {
                            translationY = outdoorDragOffsetY
                            scaleX = 1.02f
                            scaleY = 1.02f
                        }
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .pointerInput(tile) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggedOutdoor = tile
                                        outdoorDragOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        draggedOutdoor = null
                                        outdoorDragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggedOutdoor = null
                                        outdoorDragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        outdoorDragOffsetY += dragAmount.y
                                        val curIdx = latestOutdoorOrder.indexOf(tile)
                                        if (curIdx >= 0) {
                                            if (outdoorDragOffsetY > detailStepPx * 0.6f && curIdx < latestOutdoorOrder.lastIndex) {
                                                onMoveOutdoorTile(curIdx, curIdx + 1)
                                                outdoorDragOffsetY -= detailStepPx
                                            } else if (outdoorDragOffsetY < -detailStepPx * 0.6f && curIdx > 0) {
                                                onMoveOutdoorTile(curIdx, curIdx - 1)
                                                outdoorDragOffsetY += detailStepPx
                                            }
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            contentDescription = "Drag to reorder ${tile.label}",
                            tint = Color(0xFF7CE8FF),
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = tile.label,
                        color = Color.White.copy(alpha = if (isVisible) 0.95f else 0.45f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )

                    IconButton(
                        onClick = { onMoveOutdoorTile(index, index - 1) },
                        enabled = canMoveUp,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Move up",
                            tint = if (canMoveUp) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.20f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { onMoveOutdoorTile(index, index + 1) },
                        enabled = canMoveDown,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Move down",
                            tint = if (canMoveDown) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.20f),
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Switch(
                        checked = isVisible,
                        onCheckedChange = { onToggleOutdoorTileVisibility(tile) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF07182E),
                            checkedTrackColor = Color(0xFF39C4F0),
                        ),
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Restore Default Layout button
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isLayoutLocked) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (isLayoutLocked) 0.08f else 0.24f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !isLayoutLocked, onClick = onResetCardLayout),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                tint = if (isLayoutLocked) Color.White.copy(alpha = 0.35f) else Color(0xFF7CE8FF),
                modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Restore Default Layout",
                color = if (isLayoutLocked) Color.White.copy(alpha = 0.38f) else Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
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
