package com.horizon.weather.ui.weather

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.horizon.weather.R
import com.horizon.weather.data.DemoWeatherFactory
import com.horizon.weather.data.GitHubUpdateChecker
import com.horizon.weather.data.BackupPreview
import com.horizon.weather.data.BackupRestoreScope
import com.horizon.weather.data.LocationMode
import com.horizon.weather.data.UpdateCheckResult
import com.horizon.weather.model.DetailTileId
import com.horizon.weather.model.HolidayCategory
import com.horizon.weather.model.OutdoorTileId
import com.horizon.weather.model.MinutelyRainPoint
import com.horizon.weather.model.SavedLocation
import com.horizon.weather.model.SeasonalEvent
import kotlinx.coroutines.launch
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherCardId
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.WindUnit
import com.horizon.weather.model.formatTemp
import com.horizon.weather.ui.theme.HorizonWeatherTheme

@Composable
fun WeatherScreen(
    viewModel: WeatherViewModel = viewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.setLocationMode(LocationMode.AUTOMATIC, hasPermission = granted)
    }

    val triggerGpsLookup = {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            viewModel.setLocationMode(LocationMode.AUTOMATIC, hasPermission = true)
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    var pendingNotifKind by remember { mutableIntStateOf(0) } // 1 = major, 2 = everyday, 3 = morning
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        when (pendingNotifKind) {
            1 -> viewModel.setMajorWarningsEnabled(granted)
            2 -> viewModel.setEverydayAlertsEnabled(granted)
            3 -> viewModel.setMorningSummaryEnabled(granted)
            else -> viewModel.setAlertNotificationsEnabled(granted)
        }
        pendingNotifKind = 0
    }

    fun requestOrToggleNotif(kind: Int, currentEnabled: Boolean, apply: (Boolean) -> Unit) {
        val next = !currentEnabled
        if (!next) {
            apply(false)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                apply(true)
            } else {
                pendingNotifKind = kind
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            apply(true)
        }
    }

    val toggleMajorWarnings = {
        requestOrToggleNotif(1, state.majorWarningsEnabled, viewModel::setMajorWarningsEnabled)
    }
    val toggleEverydayAlerts = {
        requestOrToggleNotif(2, state.everydayAlertsEnabled, viewModel::setEverydayAlertsEnabled)
    }
    val toggleMorningSummary = {
        requestOrToggleNotif(3, state.morningSummaryEnabled, viewModel::setMorningSummaryEnabled)
    }
    val toggleAlertNotifications = {
        requestOrToggleNotif(0, state.alertNotificationsEnabled, viewModel::setAlertNotificationsEnabled)
    }

    WeatherScreenContent(
        state = state,
        onSelectLive = viewModel::selectLiveMode,
        onSelectDemo = viewModel::selectDemoScene,
        onToggleUnit = viewModel::toggleUnit,
        onSelectWindUnit = viewModel::setWindUnit,
        onToggleAlertNotifications = toggleAlertNotifications,
        onToggleMajorWarnings = toggleMajorWarnings,
        onToggleEverydayAlerts = toggleEverydayAlerts,
        onToggleMorningSummary = toggleMorningSummary,
        onSetMorningSummaryTime = viewModel::setMorningSummaryTime,
        onSwipeLocation = viewModel::selectAdjacentLocation,
        onRefresh = {
            if (state.locationMode == LocationMode.AUTOMATIC) triggerGpsLookup() else viewModel.refreshLiveWeather()
        },
        onUseGps = triggerGpsLookup,
        onOpenOptions = viewModel::openOptions,
        onCloseOptions = viewModel::closeOptions,
        onSelectLocationMode = { mode ->
            if (mode == LocationMode.AUTOMATIC) {
                triggerGpsLookup()
            } else {
                viewModel.setLocationMode(LocationMode.MANUAL, hasPermission = false)
            }
        },
        onSelectWidgetLocation = viewModel::setWidgetLocation,
        onSelectRefreshInterval = viewModel::setRefreshInterval,
        onToggleDevAnimationBar = viewModel::toggleDevAnimationBar,
        onToggleSeasonalDecor = viewModel::toggleSeasonalDecor,
        onToggleFullScreenWeatherEffects = viewModel::toggleFullScreenWeatherEffects,
        onToggleLayoutLocked = viewModel::toggleLayoutLocked,
        onToggleCardVisibility = viewModel::toggleCardVisibility,
        onMoveCard = viewModel::moveCard,
        onMoveTabletCard = viewModel::moveTabletCard,
        onNudgeTabletCard = viewModel::nudgeTabletCard,
        onToggleDetailTileVisibility = viewModel::toggleDetailTileVisibility,
        onMoveDetailTile = viewModel::moveDetailTile,
        onToggleOutdoorTileVisibility = viewModel::toggleOutdoorTileVisibility,
        onMoveOutdoorTile = viewModel::moveOutdoorTile,
        onResetCardLayout = viewModel::resetCardLayout,
        onSaveLayoutPreset = viewModel::saveLayoutPreset,
        onApplyLayoutPreset = viewModel::applyLayoutPreset,
        onDeleteLayoutPreset = viewModel::deleteLayoutPreset,
        onExportBackup = viewModel::exportSettingsBackup,
        onInspectBackup = viewModel::inspectSettingsBackup,
        onImportBackup = viewModel::importSettingsBackup,
        onResetAllSettings = viewModel::resetAllSettings,
        onToggleHolidayCategory = viewModel::toggleHolidayCategory,
        onSetAnimationOverride = viewModel::setAnimationOverride,
        onToggleNightOverride = viewModel::toggleNightOverride,
        onSetSeasonalOverride = viewModel::setSeasonalOverride,
        onSetWindOverride = viewModel::setWindOverride,
        onToggleFrostOverride = viewModel::toggleFrostOverride,
        onToggleWidgetShowClock = viewModel::toggleWidgetShowClock,
        onSetWidgetTextScale = viewModel::setWidgetTextScale,
        onSetWidgetBgAlpha = viewModel::setWidgetBgAlpha,
        onSelectLocation = viewModel::selectSavedLocation,
        onRemoveSavedLocation = viewModel::removeSavedLocation,
        onOpenSearch = viewModel::openSearch,
        onCloseSearch = viewModel::closeSearch,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onPickSearchResult = viewModel::addAndSelectLocation,
        onPickCoordinates = viewModel::selectManualCoordinates,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreenContent(
    state: WeatherUiState,
    onSelectLive: () -> Unit,
    onSelectDemo: (WeatherCondition) -> Unit,
    onToggleUnit: () -> Unit,
    onSelectWindUnit: (WindUnit) -> Unit = {},
    onToggleAlertNotifications: () -> Unit = {},
    onToggleMajorWarnings: () -> Unit = {},
    onToggleEverydayAlerts: () -> Unit = {},
    onToggleMorningSummary: () -> Unit = {},
    onSetMorningSummaryTime: (Int, Int) -> Unit = { _, _ -> },
    onSwipeLocation: (Int) -> Unit = {},
    onRefresh: () -> Unit,
    onUseGps: () -> Unit = {},
    onOpenOptions: () -> Unit = {},
    onCloseOptions: () -> Unit = {},
    onSelectLocationMode: (LocationMode) -> Unit = {},
    onSelectWidgetLocation: (SavedLocation?) -> Unit = {},
    onSelectRefreshInterval: (Int) -> Unit = {},
    onToggleDevAnimationBar: () -> Unit = {},
    onToggleSeasonalDecor: () -> Unit = {},
    onToggleFullScreenWeatherEffects: () -> Unit = {},
    onToggleLayoutLocked: () -> Unit = {},
    onToggleCardVisibility: (WeatherCardId) -> Unit = {},
    onMoveCard: (Int, Int) -> Unit = { _, _ -> },
    onMoveTabletCard: (WeatherCardId, Boolean, WeatherCardId?, Boolean) -> Unit = { _, _, _, _ -> },
    onNudgeTabletCard: (WeatherCardId, Boolean) -> Unit = { _, _ -> },
    onToggleDetailTileVisibility: (DetailTileId) -> Unit = {},
    onMoveDetailTile: (Int, Int) -> Unit = { _, _ -> },
    onToggleOutdoorTileVisibility: (OutdoorTileId) -> Unit = {},
    onMoveOutdoorTile: (Int, Int) -> Unit = { _, _ -> },
    onResetCardLayout: () -> Unit = {},
    onSaveLayoutPreset: (String) -> Unit = {},
    onApplyLayoutPreset: (String) -> Unit = {},
    onDeleteLayoutPreset: (String) -> Unit = {},
    onExportBackup: () -> String = { "" },
    onInspectBackup: (String) -> Result<BackupPreview> = { Result.failure(IllegalStateException()) },
    onImportBackup: (String, BackupRestoreScope) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onResetAllSettings: () -> Unit = {},
    onToggleHolidayCategory: (HolidayCategory) -> Unit = {},
    onSetAnimationOverride: (WeatherCondition?) -> Unit = {},
    onToggleNightOverride: () -> Unit = {},
    onSetSeasonalOverride: (SeasonalEvent?) -> Unit = {},
    onSetWindOverride: (Int?) -> Unit = {},
    onToggleFrostOverride: () -> Unit = {},
    onToggleWidgetShowClock: () -> Unit = {},
    onSetWidgetTextScale: (Float) -> Unit = {},
    onSetWidgetBgAlpha: (Float) -> Unit = {},
    onSelectLocation: (Int) -> Unit,
    onRemoveSavedLocation: (Int) -> Unit = {},
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onPickSearchResult: (SavedLocation) -> Unit,
    onPickCoordinates: (Double, Double) -> Unit = { _, _ -> },
) {
    val snapshot = state.snapshot
    val visualCondition = state.animationOverride ?: snapshot.condition
    val visualIsDay = when {
        state.isNightOverride != null -> !state.isNightOverride
        visualCondition == WeatherCondition.CLEAR_NIGHT -> false
        visualCondition == WeatherCondition.SUNNY || visualCondition == WeatherCondition.GOLDEN_HOUR -> true
        else -> snapshot.isDay
    }
    val palette = visualCondition.toPalette(isDay = visualIsDay)
    val autoSeasonalEvent = remember(state.enabledHolidayCategories) {
        SeasonalEvent.forDate(enabledCategories = state.enabledHolidayCategories)
    }
    val activeSeasonalEvent = state.seasonalOverride
        ?: if (state.seasonalDecorEnabled) autoSeasonalEvent else SeasonalEvent.NONE
    var isRadarFullscreen by remember { mutableStateOf(false) }
    var isAboutOpen by remember { mutableStateOf(false) }
    var hourlyDialogDay by remember { mutableStateOf<Int?>(null) }
    var sceneTapNormalized by remember { mutableStateOf<Offset?>(null) }
    var sceneTapId by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val canvasHeightPx = with(density) { 490.dp.toPx() }
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600
    val scrollState = rememberScrollState()
    // Read ONLY in draw/graphicsLayer phases so scrolling triggers ZERO recompositions!
    val scrollProgressProvider: () -> Float = {
        (scrollState.value / 420f).coerceIn(0f, 1f)
    }
    val rootBackdropBrush = remember(palette) {
        Brush.verticalGradient(
            0.0f to palette.skyTop,
            0.42f to palette.lowerBackdropTop,
            1.0f to palette.lowerBackdropBottom,
        )
    }
    val scrollScrimBrush = remember(palette) {
        Brush.verticalGradient(
            0.0f to palette.lowerBackdropTop.copy(alpha = 0.94f),
            0.55f to palette.lowerBackdropTop.copy(alpha = 0.97f),
            1.0f to palette.lowerBackdropBottom.copy(alpha = 0.99f),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(rootBackdropBrush)
    ) {
        // Full-bleed illustrated landscape in the upper portion (draw-phase parallax, zero recompositions)
        IllustratedLandscapeCanvas(
            condition = visualCondition,
            palette = palette,
            isDay = visualIsDay,
            daylightProgress = snapshot.daylightProgress,
            moonPhaseName = snapshot.moonPhaseName,
            moonIllumination = snapshot.moonIllumination,
            windKmh = state.windOverrideKmh ?: snapshot.windKmh,
            windDirectionDeg = snapshot.windDirectionDeg,
            tempC = if (state.frostOverride) -2 else snapshot.tempC,
            skipPrecipitationOverlay = state.fullScreenWeatherEffects,
            scrollProgressProvider = scrollProgressProvider,
            seasonalEvent = activeSeasonalEvent,
            sceneTapNormalized = sceneTapNormalized,
            sceneTapId = sceneTapId,
            modifier = Modifier
                .fillMaxWidth()
                .height(490.dp),
        )

        // Smooth GPU-only scroll scrim so cards stay crisp and readable with zero recomposition jank
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrollProgressProvider() }
                .background(scrollScrimBrush)
        )

        // Scrollable foreground content with Pull-to-Refresh (verticalScroll keeps WebView & cards alive)
        PullToRefreshBox(
            isRefreshing = state.isLoading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .pointerInput(canvasHeightPx, statusBarTopPx) {
                        detectTapGestures { offset ->
                            val screenY = (offset.y - scrollState.value) + statusBarTopPx
                            val yFrac = (screenY / canvasHeightPx)
                            val xFrac = (offset.x / size.width.coerceAtLeast(1))
                            if (yFrac in 0.06f..0.96f) {
                                sceneTapNormalized = Offset(xFrac.coerceIn(0f, 1f), yFrac.coerceIn(0f, 1f))
                                sceneTapId += 1
                            }
                        }
                    }
                    .padding(bottom = 28.dp),
            ) {
            // Top bar: Search, Options, GPS, Unit, Refresh on right (leaves top-left sky completely clean)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)),
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenSearch),
                    ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search location",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)),
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenOptions),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Options",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)),
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onUseGps),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MyLocation,
                                    contentDescription = "Use GPS location",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        if (!state.isDemoMode) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)),
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onRefresh),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (state.isLoading) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Refresh",
                                            tint = Color.White,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

            // Full-width location row directly below the action bar (tappable to open Search)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenSearch),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = "Location",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = snapshot.locationName,
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Hero temperature block (left-aligned; swipe horizontally when 2+ cities saved)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(state.savedLocations.size) {
                        if (state.savedLocations.size > 1) {
                            var totalDrag = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { totalDrag = 0f },
                                onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                                onDragEnd = {
                                    if (totalDrag < -90f) {
                                        onSwipeLocation(1)
                                    } else if (totalDrag > 90f) {
                                        onSwipeLocation(-1)
                                    }
                                },
                            )
                        }
                    }
                    .padding(horizontal = 24.dp),
            ) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${snapshot.tempC.formatTemp(state.unit)}°",
                    color = Color.White,
                    fontSize = 86.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-3).sp,
                    lineHeight = 88.sp,
                )
                Text(
                    text = snapshot.condition.label,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "↑ ${snapshot.highC.formatTemp(state.unit)}°  /  ↓ ${snapshot.lowC.formatTemp(state.unit)}°",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Feels like ${snapshot.feelsLikeC.formatTemp(state.unit)}°  •  ${snapshot.updatedLabel}",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 13.sp,
                )
                if (state.savedLocations.size > 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(state.savedLocations.size) { idx ->
                            val active = idx == state.selectedLocationIndex
                            Box(
                                modifier = Modifier
                                    .size(if (active) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (active) 0.95f else 0.40f))
                                    .clickable { onSelectLocation(idx) }
                            )
                        }
                    }
                }
            }

            // Developer Weather Animation Override Bar (only shown when enabled in Options)
            if (state.devAnimationBarEnabled) {
                Spacer(modifier = Modifier.height(18.dp))
                DemoSceneSwitcherBar(
                    isDemoMode = state.animationOverride != null,
                    activeCondition = state.animationOverride ?: snapshot.condition,
                    isNight = !visualIsDay,
                    onToggleNight = onToggleNightOverride,
                    seasonalOverride = state.seasonalOverride,
                    onSelectSeasonal = onSetSeasonalOverride,
                    windOverrideKmh = state.windOverrideKmh,
                    onSelectWind = onSetWindOverride,
                    frostOverride = state.frostOverride,
                    onToggleFrost = onToggleFrostOverride,
                    onSelectLive = { onSetAnimationOverride(null) },
                    onSelectDemo = { cond -> onSetAnimationOverride(cond) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Error banner if offline
            AnimatedVisibility(visible = state.errorMessage != null) {
                Surface(
                    color = Color(0x66D32F2F),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            // Severe Weather Alert Banner (when active)
            if (snapshot.alert != null) {
                Spacer(modifier = Modifier.height(if (state.devAnimationBarEnabled) 36.dp else 82.dp))
                SevereWeatherAlertCard(
                    alert = snapshot.alert,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Next-Hour 15-Minute Rain Timeline (shown when rain is active/approaching or previewing Rainy/Storm)
            val effectiveMinutelyRain = remember(snapshot.minutelyRain, state.animationOverride) {
                val liveHasRain = snapshot.minutelyRain.any { it.precipMm >= 0.05f }
                when {
                    liveHasRain -> snapshot.minutelyRain
                    state.animationOverride == WeatherCondition.DRIZZLE -> listOf(
                        MinutelyRainPoint("Now", 0.1f),
                        MinutelyRainPoint("+15m", 0.2f),
                        MinutelyRainPoint("+30m", 0.2f),
                        MinutelyRainPoint("+45m", 0.1f),
                        MinutelyRainPoint("+60m", 0.1f),
                        MinutelyRainPoint("+75m", 0.0f),
                    )
                    state.animationOverride == WeatherCondition.LIGHT_RAIN -> listOf(
                        MinutelyRainPoint("Now", 0.2f),
                        MinutelyRainPoint("+15m", 0.5f),
                        MinutelyRainPoint("+30m", 0.7f),
                        MinutelyRainPoint("+45m", 0.4f),
                        MinutelyRainPoint("+60m", 0.2f),
                        MinutelyRainPoint("+75m", 0.0f),
                    )
                    state.animationOverride == WeatherCondition.RAINY -> listOf(
                        MinutelyRainPoint("Now", 0.0f),
                        MinutelyRainPoint("+15m", 0.4f),
                        MinutelyRainPoint("+30m", 1.1f),
                        MinutelyRainPoint("+45m", 0.8f),
                        MinutelyRainPoint("+60m", 0.3f),
                        MinutelyRainPoint("+75m", 0.0f),
                    )
                    state.animationOverride == WeatherCondition.THUNDERSTORM -> listOf(
                        MinutelyRainPoint("Now", 1.8f),
                        MinutelyRainPoint("+15m", 3.4f),
                        MinutelyRainPoint("+30m", 2.6f),
                        MinutelyRainPoint("+45m", 1.2f),
                        MinutelyRainPoint("+60m", 0.5f),
                        MinutelyRainPoint("+75m", 0.1f),
                    )
                    else -> emptyList()
                }
            }

            // Forecast cards: 2-column responsive grid on tablets (>= 600dp), clean stack on phones
            val topGap = when {
                snapshot.alert != null -> 14.dp
                state.devAnimationBarEnabled -> 48.dp
                else -> 94.dp
            }
            Spacer(modifier = Modifier.height(topGap))

            if (effectiveMinutelyRain.isNotEmpty()) {
                NextHourRainCard(
                    points = effectiveMinutelyRain,
                    palette = palette,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            fun isCardVisible(card: WeatherCardId): Boolean =
                card !in state.hiddenCards && when (card) {
                    WeatherCardId.TODAYS_TEMP -> snapshot.yesterdayTempDiffC != null
                    WeatherCardId.HISTORICAL_DAY -> snapshot.lastYearYear != null
                    else -> true
                }

            val visibleCards = state.cardOrder.filter(::isCardVisible)
            val tabletLeftVisible = state.tabletLeftCards.filter(::isCardVisible)
            val tabletRightVisible = state.tabletRightCards.filter(::isCardVisible)

            // On-screen drag-to-reorder state with real boundsInWindow() above/below & column-end drop targets
            var draggedHomeCard by remember { mutableStateOf<WeatherCardId?>(null) }
            var homeDragX by remember { mutableFloatStateOf(0f) }
            var homeDragY by remember { mutableFloatStateOf(0f) }
            var hoveredTargetCard by remember { mutableStateOf<WeatherCardId?>(null) }
            var hoveredInsertAfter by remember { mutableStateOf(false) }
            var hoveredColumnEndRight by remember { mutableStateOf<Boolean?>(null) }
            val cardBounds = remember { mutableStateMapOf<WeatherCardId, Rect>() }
            var leftEndBounds by remember { mutableStateOf<Rect?>(null) }
            var rightEndBounds by remember { mutableStateOf<Rect?>(null) }
            val latestOrder by rememberUpdatedState(state.cardOrder)
            val latestTabletRight by rememberUpdatedState(state.tabletRightCards)

            fun updateDropHover(dragging: WeatherCardId, dx: Float, dy: Float) {
                val origin = cardBounds[dragging] ?: return
                val fingerPoint = Offset(origin.center.x + dx, origin.top + 44f + dy)
                if (isTablet) {
                    if (leftEndBounds?.contains(fingerPoint) == true) {
                        hoveredTargetCard = null
                        hoveredColumnEndRight = false
                        return
                    }
                    if (rightEndBounds?.contains(fingerPoint) == true) {
                        hoveredTargetCard = null
                        hoveredColumnEndRight = true
                        return
                    }
                }
                hoveredColumnEndRight = null
                // 1. Direct hit inside another visible card's bounds
                val activeIds = if (isTablet) (tabletLeftVisible + tabletRightVisible).toSet() else visibleCards.toSet()
                val direct = cardBounds.entries.firstOrNull { (id, rect) ->
                    id != dragging && id in activeIds && rect.contains(fingerPoint)
                }
                if (direct != null) {
                    hoveredTargetCard = direct.key
                    hoveredInsertAfter = fingerPoint.y > direct.value.center.y
                    return
                }
                // 2. Nearest card (or bottom of the column the finger is in on tablet)
                val nearest = cardBounds.entries
                    .filter { it.key != dragging && it.key in activeIds }
                    .minByOrNull { (_, rect) ->
                        val cx = rect.center.x - fingerPoint.x
                        val cy = rect.center.y - fingerPoint.y
                        cx * cx + cy * cy
                    }
                if (nearest != null) {
                    // If on tablet and finger is well below the lowest card in that column, drop at column end
                    val isRight = nearest.key in latestTabletRight
                    val colEndRect = if (isRight) rightEndBounds else leftEndBounds
                    if (isTablet && colEndRect != null && fingerPoint.y > nearest.value.bottom + 24f) {
                        hoveredTargetCard = null
                        hoveredColumnEndRight = isRight
                    } else {
                        hoveredTargetCard = nearest.key
                        hoveredInsertAfter = fingerPoint.y > nearest.value.center.y
                    }
                }
            }

            if (!state.isLayoutLocked) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC0D2342),
                    border = BorderStroke(1.dp, Color(0xFF39C4F0).copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = Color(0xFF7CE8FF),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Edit Layout Mode",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Drag ≡ headers to move tiles, or tap Lock when done",
                                color = Color.White.copy(alpha = 0.74f),
                                fontSize = 11.sp,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onResetCardLayout),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Reset layout",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF39C4F0),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onToggleLayoutLocked),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Lock layout",
                                    tint = Color(0xFF07182E),
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Lock", color = Color(0xFF07182E), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            @Composable
            fun RenderRawCard(card: WeatherCardId, cardModifier: Modifier) {
                when (card) {
                    WeatherCardId.WEATHER_BRIEF -> WeatherBriefCard(
                        snapshot = snapshot,
                        unit = state.unit,
                        windUnit = state.windUnit,
                        palette = palette,
                        modifier = cardModifier,
                    )
                    WeatherCardId.HOURLY_FORECAST -> HourlyForecastCard(
                        snapshot = snapshot,
                        palette = palette,
                        unit = state.unit,
                        onOpen48Hour = { hourlyDialogDay = 0 },
                        modifier = cardModifier,
                    )
                    WeatherCardId.TODAYS_TEMP -> TodaysTemperatureCard(
                        snapshot = snapshot,
                        unit = state.unit,
                        palette = palette,
                        modifier = cardModifier,
                    )
                    WeatherCardId.HISTORICAL_DAY -> HistoricalDayCard(
                        snapshot = snapshot,
                        unit = state.unit,
                        palette = palette,
                        modifier = cardModifier,
                    )
                    WeatherCardId.OUTDOOR_COMFORT -> OutdoorActivityCard(
                        snapshot = snapshot,
                        windUnit = state.windUnit,
                        palette = palette,
                        tileOrder = state.outdoorTileOrder,
                        hiddenTiles = state.hiddenOutdoorTiles,
                        modifier = cardModifier,
                    )
                    WeatherCardId.WIND_FORECAST -> WindForecastCard(
                        snapshot = snapshot,
                        windUnit = state.windUnit,
                        palette = palette,
                        modifier = cardModifier,
                    )
                    WeatherCardId.DAILY_FORECAST -> DailyForecastCard(
                        daily = snapshot.daily,
                        palette = palette,
                        unit = state.unit,
                        windUnit = state.windUnit,
                        onOpenDayHourly = { dayIdx -> hourlyDialogDay = dayIdx },
                        modifier = cardModifier,
                    )
                    WeatherCardId.WEEKEND_OUTLOOK -> WeekendOutlookCard(
                        daily = snapshot.daily,
                        palette = palette,
                        unit = state.unit,
                        windUnit = state.windUnit,
                        onOpenDayHourly = { dayIdx -> hourlyDialogDay = dayIdx },
                        modifier = cardModifier,
                    )
                    WeatherCardId.PRECIPITATION -> PrecipitationCard(
                        snapshot = snapshot,
                        palette = palette,
                        modifier = cardModifier,
                    )
                    WeatherCardId.LIVE_RADAR -> InteractiveRadarCard(
                        snapshot = snapshot,
                        palette = palette,
                        onOpenFullscreen = { isRadarFullscreen = true },
                        modifier = cardModifier,
                    )
                    WeatherCardId.AIR_QUALITY -> AirQualityPollenCard(
                        snapshot = snapshot,
                        palette = palette,
                        modifier = cardModifier,
                    )
                    WeatherCardId.SUN_MOON -> SunMoonCard(
                        snapshot = snapshot,
                        palette = palette,
                        modifier = cardModifier,
                    )
                    WeatherCardId.DETAIL_TILES -> ExpandedMetricsGrid(
                        snapshot = snapshot,
                        palette = palette,
                        unit = state.unit,
                        windUnit = state.windUnit,
                        tileOrder = state.detailTileOrder,
                        hiddenTiles = state.hiddenDetailTiles,
                        modifier = cardModifier,
                    )
                }
            }

            @Composable
            fun RenderWeatherCard(card: WeatherCardId, cardModifier: Modifier) {
                if (state.isLayoutLocked) {
                    RenderRawCard(card, cardModifier)
                } else {
                    val isDragging = draggedHomeCard == card
                    val isDropTarget = hoveredTargetCard == card && draggedHomeCard != null && draggedHomeCard != card
                    val isDraggableOnTablet = !isTablet || card != WeatherCardId.WEATHER_BRIEF
                    val (canMoveUp, canMoveDown) = if (isTablet) {
                        val colList = if (card in state.tabletRightCards) state.tabletRightCards else state.tabletLeftCards
                        val colIdx = colList.indexOf(card)
                        (colIdx > 0) to (colIdx in 0 until colList.lastIndex)
                    } else {
                        val orderIdx = state.cardOrder.indexOf(card)
                        (orderIdx > 0) to (orderIdx in 0 until state.cardOrder.lastIndex)
                    }
                    Column(
                        modifier = cardModifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                if (!isDragging) {
                                    cardBounds[card] = coords.boundsInWindow()
                                }
                            }
                            .zIndex(if (isDragging) 2f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationX = homeDragX
                                    translationY = homeDragY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                    alpha = 0.92f
                                }
                            },
                    ) {
                        if (isDropTarget && !hoveredInsertAfter) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF69F0AE)),
                            )
                        }
                        // Compact drag & edit handle header right above each tile when unlocked
                        Surface(
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                            color = when {
                                isDragging -> Color(0xE61A3E6E)
                                isDropTarget -> Color(0xE6124B6E)
                                else -> Color(0xB80E2240)
                            },
                            border = BorderStroke(
                                width = if (isDragging || isDropTarget) 2.dp else 1.dp,
                                color = when {
                                    isDropTarget -> Color(0xFF69F0AE)
                                    isDragging -> Color(0xFF39C4F0)
                                    else -> Color(0xFF39C4F0).copy(alpha = 0.45f)
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                                .pointerInput(card, isDraggableOnTablet) {
                                    if (!isDraggableOnTablet) return@pointerInput
                                    detectDragGestures(
                                        onDragStart = {
                                            draggedHomeCard = card
                                            homeDragX = 0f
                                            homeDragY = 0f
                                            hoveredTargetCard = null
                                            hoveredColumnEndRight = null
                                        },
                                        onDragEnd = {
                                            if (isTablet) {
                                                val endColRight = hoveredColumnEndRight
                                                val target = hoveredTargetCard
                                                if (endColRight != null) {
                                                    onMoveTabletCard(card, endColRight, null, true)
                                                } else if (target != null && target != card) {
                                                    val targetInRight = target in latestTabletRight
                                                    onMoveTabletCard(card, targetInRight, target, hoveredInsertAfter)
                                                }
                                            } else {
                                                val target = hoveredTargetCard
                                                val fromIdx = latestOrder.indexOf(card)
                                                val rawTo = if (target != null) latestOrder.indexOf(target) else -1
                                                if (fromIdx >= 0 && rawTo >= 0 && fromIdx != rawTo) {
                                                    val toIdx = when {
                                                        hoveredInsertAfter && fromIdx < rawTo -> rawTo
                                                        hoveredInsertAfter && fromIdx > rawTo -> (rawTo + 1).coerceAtMost(latestOrder.lastIndex)
                                                        !hoveredInsertAfter && fromIdx < rawTo -> (rawTo - 1).coerceAtLeast(0)
                                                        else -> rawTo
                                                    }
                                                    onMoveCard(fromIdx, toIdx)
                                                }
                                            }
                                            draggedHomeCard = null
                                            hoveredTargetCard = null
                                            hoveredColumnEndRight = null
                                            homeDragX = 0f
                                            homeDragY = 0f
                                        },
                                        onDragCancel = {
                                            draggedHomeCard = null
                                            hoveredTargetCard = null
                                            hoveredColumnEndRight = null
                                            homeDragX = 0f
                                            homeDragY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            homeDragX += if (isTablet) dragAmount.x else 0f
                                            homeDragY += dragAmount.y
                                            updateDropHover(card, homeDragX, homeDragY)
                                        },
                                    )
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = "Drag ${card.label}",
                                    tint = if (isDropTarget) Color(0xFF69F0AE) else Color(0xFF7CE8FF),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isDropTarget -> if (hoveredInsertAfter) "Insert below ${card.label}" else "Insert above ${card.label}"
                                        isDragging && hoveredColumnEndRight != null ->
                                            "${card.label}  →  Bottom of ${if (hoveredColumnEndRight == true) "Right" else "Left"}"
                                        isDragging && hoveredTargetCard != null ->
                                            "${card.label}  →  ${if (hoveredInsertAfter) "below" else "above"} ${hoveredTargetCard!!.label}"
                                        else -> card.label
                                    },
                                    color = when {
                                        isDropTarget -> Color(0xFF69F0AE)
                                        isDragging -> Color(0xFF7CE8FF)
                                        else -> Color.White
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        if (isTablet) {
                                            if (canMoveUp) onNudgeTabletCard(card, true)
                                        } else {
                                            val idx = state.cardOrder.indexOf(card)
                                            if (idx > 0) onMoveCard(idx, idx - 1)
                                        }
                                    },
                                    enabled = canMoveUp,
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Move up",
                                        tint = if (canMoveUp) Color.White else Color.White.copy(alpha = 0.25f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (isTablet) {
                                            if (canMoveDown) onNudgeTabletCard(card, false)
                                        } else {
                                            val idx = state.cardOrder.indexOf(card)
                                            if (idx in 0 until state.cardOrder.lastIndex) onMoveCard(idx, idx + 1)
                                        }
                                    },
                                    enabled = canMoveDown,
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Move down",
                                        tint = if (canMoveDown) Color.White else Color.White.copy(alpha = 0.25f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleCardVisibility(card) },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = "Hide ${card.label}",
                                        tint = Color(0xFFFFAB91),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        RenderRawCard(card, Modifier)
                        if (isDropTarget && hoveredInsertAfter) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF69F0AE)),
                            )
                        }
                    }
                }
            }

            if (isTablet) {
                if (isCardVisible(WeatherCardId.WEATHER_BRIEF)) {
                    RenderWeatherCard(WeatherCardId.WEATHER_BRIEF, Modifier.padding(horizontal = 16.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        tabletLeftVisible.forEach { card -> RenderWeatherCard(card, Modifier) }
                        if (!state.isLayoutLocked) {
                            val active = hoveredColumnEndRight == false
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (active) Color(0x3D69F0AE) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.22f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .onGloballyPositioned { leftEndBounds = it.boundsInWindow() },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (active) "Drop at bottom of Left column" else "Drop zone — Left column",
                                        color = if (active) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.55f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        tabletRightVisible.forEach { card -> RenderWeatherCard(card, Modifier) }
                        if (!state.isLayoutLocked) {
                            val active = hoveredColumnEndRight == true
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (active) Color(0x3D69F0AE) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.22f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .onGloballyPositioned { rightEndBounds = it.boundsInWindow() },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (active) "Drop at bottom of Right column" else "Drop zone — Right column",
                                        color = if (active) Color(0xFF69F0AE) else Color.White.copy(alpha = 0.55f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                visibleCards.forEachIndexed { idx, card ->
                    if (idx > 0) Spacer(modifier = Modifier.height(14.dp))
                    RenderWeatherCard(card, Modifier.padding(horizontal = 16.dp))
                }
            }
            }
        }

        if (state.fullScreenWeatherEffects) {
            FullScreenWeatherOverlay(
                condition = visualCondition,
                isDay = visualIsDay,
                windDirectionDeg = snapshot.windDirectionDeg,
                modifier = Modifier.fillMaxSize(),
            )
        }

        val openHourlyDay = hourlyDialogDay
        if (openHourlyDay != null) {
            Hourly48ForecastDialog(
                snapshot = snapshot,
                unit = state.unit,
                windUnit = state.windUnit,
                initialDayIndex = openHourlyDay,
                onDismiss = { hourlyDialogDay = null },
            )
        }

        if (state.isOptionsOpen) {
            TabbedSettingsSheet(
                snapshot = snapshot,
                locationMode = state.locationMode,
                widgetLocation = state.widgetLocation,
                refreshIntervalMinutes = state.refreshIntervalMinutes,
                seasonalDecorEnabled = state.seasonalDecorEnabled,
                fullScreenWeatherEffects = state.fullScreenWeatherEffects,
                cardOrder = state.cardOrder,
                hiddenCards = state.hiddenCards,
                detailTileOrder = state.detailTileOrder,
                hiddenDetailTiles = state.hiddenDetailTiles,
                outdoorTileOrder = state.outdoorTileOrder,
                hiddenOutdoorTiles = state.hiddenOutdoorTiles,
                isLayoutLocked = state.isLayoutLocked,
                layoutPresets = state.layoutPresets,
                enabledHolidayCategories = state.enabledHolidayCategories,
                alertNotificationsEnabled = state.alertNotificationsEnabled,
                majorWarningsEnabled = state.majorWarningsEnabled,
                everydayAlertsEnabled = state.everydayAlertsEnabled,
                morningSummaryEnabled = state.morningSummaryEnabled,
                morningSummaryHour = state.morningSummaryHour,
                morningSummaryMinute = state.morningSummaryMinute,
                devAnimationBarEnabled = state.devAnimationBarEnabled,
                widgetShowClock = state.widgetShowClock,
                widgetTextScale = state.widgetTextScale,
                widgetBgAlpha = state.widgetBgAlpha,
                unit = state.unit,
                windUnit = state.windUnit,
                savedLocations = state.savedLocations,
                selectedIndex = state.selectedLocationIndex,
                onSelectLocationMode = onSelectLocationMode,
                onSelectWidgetLocation = onSelectWidgetLocation,
                onSelectRefreshInterval = onSelectRefreshInterval,
                onToggleSeasonalDecor = onToggleSeasonalDecor,
                onToggleFullScreenWeatherEffects = onToggleFullScreenWeatherEffects,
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
                onExportBackup = onExportBackup,
                onInspectBackup = onInspectBackup,
                onImportBackup = onImportBackup,
                onResetAllSettings = onResetAllSettings,
                onToggleHolidayCategory = onToggleHolidayCategory,
                onToggleAlertNotifications = onToggleAlertNotifications,
                onToggleMajorWarnings = onToggleMajorWarnings,
                onToggleEverydayAlerts = onToggleEverydayAlerts,
                onToggleMorningSummary = onToggleMorningSummary,
                onSetMorningSummaryTime = onSetMorningSummaryTime,
                onToggleDevAnimationBar = onToggleDevAnimationBar,
                onToggleWidgetShowClock = onToggleWidgetShowClock,
                onSetWidgetTextScale = onSetWidgetTextScale,
                onSetWidgetBgAlpha = onSetWidgetBgAlpha,
                onOpenManualInput = {
                    onCloseOptions()
                    onOpenSearch()
                },
                onToggleUnit = onToggleUnit,
                onSelectWindUnit = onSelectWindUnit,
                onPickSavedLocation = { idx ->
                    onCloseOptions()
                    onSelectLocation(idx)
                },
                onRemoveSavedLocation = onRemoveSavedLocation,
                onDismiss = onCloseOptions,
            )
        }

        if (isAboutOpen) {
            AboutHorizonDialog(onDismiss = { isAboutOpen = false })
        }

        if (isRadarFullscreen) {
            FullscreenRadarDialog(
                snapshot = snapshot,
                onDismiss = { isRadarFullscreen = false },
            )
        }

        if (state.isSearchOpen) {
            CitySearchDialog(
                query = state.searchQuery,
                results = state.searchResults,
                isSearching = state.isSearching,
                savedLocations = state.savedLocations,
                onQueryChange = onSearchQueryChange,
                onPick = onPickSearchResult,
                onUseGps = onUseGps,
                onPickCoordinates = onPickCoordinates,
                onDismiss = onCloseSearch,
            )
        }
    }
}

@Composable
private fun BottomWeatherBar(
    locationCount: Int,
    selectedIndex: Int,
    onOpenOptions: () -> Unit,
    onSelectIndex: (Int) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color(0xF5081B38),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onOpenOptions) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Options menu",
                    tint = Color.White,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(locationCount) { idx ->
                    val active = idx == selectedIndex
                    Box(
                        modifier = Modifier
                            .size(if (active) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (active) 1f else 0.42f))
                            .clickable { onSelectIndex(idx) }
                    )
                }
            }

            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search city",
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun WeatherOptionsDialog(
    locationMode: LocationMode,
    widgetLocation: SavedLocation?,
    refreshIntervalMinutes: Int,
    seasonalDecorEnabled: Boolean,
    alertNotificationsEnabled: Boolean,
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
    onToggleAlertNotifications: () -> Unit,
    onToggleDevAnimationBar: () -> Unit,
    onToggleWidgetShowClock: () -> Unit,
    onSetWidgetTextScale: (Float) -> Unit,
    onSetWidgetBgAlpha: (Float) -> Unit,
    onOpenManualInput: () -> Unit,
    onToggleUnit: () -> Unit,
    onSelectWindUnit: (WindUnit) -> Unit,
    onPickSavedLocation: (Int) -> Unit,
    onRemoveSavedLocation: (Int) -> Unit,
    onOpenAbout: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val appVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.1"
        }.getOrDefault("1.0.1")
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF0E2544),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_horizon_weather_logo),
                            contentDescription = "Horizon Weather",
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Horizon",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                VersionPill(version = "v$appVersion")
                            }
                            Text(
                                text = "Weather & Widget Settings",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 11.sp,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close options", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Location Mode",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Automatic GPS Option
                LocationModeOptionCard(
                    title = "Automatic Location",
                    subtitle = "Use GPS / network to detect your current city",
                    icon = Icons.Rounded.MyLocation,
                    selected = locationMode == LocationMode.AUTOMATIC,
                    onClick = {
                        onSelectLocationMode(LocationMode.AUTOMATIC)
                        onDismiss()
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Manual Location Option
                LocationModeOptionCard(
                    title = "Manual Location Input",
                    subtitle = "Search by city, postcode, or lat, lon coordinates",
                    icon = Icons.Rounded.EditLocationAlt,
                    selected = locationMode == LocationMode.MANUAL,
                    onClick = {
                        onSelectLocationMode(LocationMode.MANUAL)
                        onOpenManualInput()
                    },
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Temperature unit row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onToggleUnit)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Temperature Unit",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0x3339C4F0),
                        border = BorderStroke(1.dp, Color(0xFF7CE8FF).copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = if (unit == TempUnit.CELSIUS) "Celsius (°C)" else "Fahrenheit (°F)",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Wind & Distance unit row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable {
                            onSelectWindUnit(if (windUnit == WindUnit.KMH) WindUnit.MPH else WindUnit.KMH)
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Wind & Distance",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0x3339C4F0),
                        border = BorderStroke(1.dp, Color(0xFF7CE8FF).copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = if (windUnit == WindUnit.KMH) "km/h & km" else "mph & miles",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Opt-in Severe Weather & Rain Starting Soon Notifications
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onToggleAlertNotifications)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Weather & Rain Alerts",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Notify for warnings or rain starting soon",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.sp,
                        )
                    }
                    Switch(
                        checked = alertNotificationsEnabled,
                        onCheckedChange = { onToggleAlertNotifications() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF07182E),
                            checkedTrackColor = Color(0xFF39C4F0),
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Widget Appearance",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onToggleWidgetShowClock)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Clock on Widgets",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Hide clock for pure weather widgets",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.sp,
                        )
                    }
                    Switch(
                        checked = widgetShowClock,
                        onCheckedChange = { onToggleWidgetShowClock() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF07182E),
                            checkedTrackColor = Color(0xFF39C4F0),
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Transparent Widget Background Opacity selector
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Transparent Widget Backdrop",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            0f to "0%",
                            0.25f to "25%",
                            0.50f to "50%",
                            0.75f to "75%",
                        ).forEach { (alphaVal, label) ->
                            val selected = kotlin.math.abs(widgetBgAlpha - alphaVal) < 0.05f
                            Surface(
                                shape = CircleShape,
                                color = if (selected) Color(0xFF39C4F0) else Color.White.copy(alpha = 0.10f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .clickable { onSetWidgetBgAlpha(alphaVal) },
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

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Widget Font Size",
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 11.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        0.85f to "Small",
                        1.0f to "Normal",
                        1.18f to "Large",
                        1.35f to "XL",
                    ).forEach { (scaleVal, label) ->
                        val active = kotlin.math.abs(widgetTextScale - scaleVal) < 0.05f
                        Surface(
                            shape = CircleShape,
                            color = if (active) Color(0xFF39C4F0) else Color.White.copy(alpha = 0.10f),
                            border = BorderStroke(
                                1.dp,
                                if (active) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.2f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { onSetWidgetTextScale(scaleVal) },
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) Color(0xFF07182E) else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Widget Auto-Refresh",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(15 to "15m", 30 to "30m", 60 to "1h", 0 to "Off").forEach { (mins, label) ->
                        val active = refreshIntervalMinutes == mins
                        Surface(
                            shape = CircleShape,
                            color = if (active) Color(0xFF39C4F0) else Color.White.copy(alpha = 0.10f),
                            border = BorderStroke(
                                1.dp,
                                if (active) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.2f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { onSelectRefreshInterval(mins) },
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) Color(0xFF07182E) else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Widget Weather Location",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(6.dp))

                // Follow App option
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (widgetLocation == null) Color(0x3339C4F0) else Color.White.copy(alpha = 0.06f))
                        .clickable { onSelectWidgetLocation(null) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (widgetLocation == null) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (widgetLocation == null) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Follow App Location",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (widgetLocation == null) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                savedLocations.take(5).forEach { loc ->
                    val isPinned = widgetLocation != null &&
                        widgetLocation.name.equals(loc.name, ignoreCase = true) &&
                        widgetLocation.region.equals(loc.region, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isPinned) Color(0x3339C4F0) else Color.Transparent)
                            .clickable { onSelectWidgetLocation(loc) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isPinned) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = loc.name,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = if (isPinned) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        if (loc.region.isNotBlank()) {
                            Text(
                                text = loc.region,
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "App Saved Locations",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(6.dp))

                if (savedLocations.isEmpty()) {
                    Text(
                        text = "No saved locations yet. Tap Manual Location Input or Automatic Location above.",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }

                savedLocations.forEachIndexed { idx, loc ->
                    val isSelected = idx == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable { onPickSavedLocation(idx) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = if (isSelected) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = loc.name,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            if (loc.region.isNotBlank()) {
                                Text(
                                    text = loc.region,
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 11.sp,
                                )
                            }
                        }
                        IconButton(
                            onClick = { onRemoveSavedLocation(idx) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove ${loc.name}",
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Scene & Appearance",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onToggleSeasonalDecor)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Seasonal Decorations",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Christmas, Halloween & Easter cabin decor",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.sp,
                        )
                    }
                    Switch(
                        checked = seasonalDecorEnabled,
                        onCheckedChange = { onToggleSeasonalDecor() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF07182E),
                            checkedTrackColor = Color(0xFF39C4F0),
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Developer Options",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onToggleDevAnimationBar)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Animation Preview Bar",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Show weather override chips on main view",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.sp,
                        )
                    }
                    Switch(
                        checked = devAnimationBarEnabled,
                        onCheckedChange = { onToggleDevAnimationBar() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF07182E),
                            checkedTrackColor = Color(0xFF39C4F0),
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // About Horizon Weather button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onOpenAbout)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = Color(0xFF7CE8FF),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "About Horizon Weather",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    VersionPill(version = "v$appVersion")
                }
            }
        }
    }
}

@Composable
private fun VersionPill(
    version: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF2DD4BF),
                        Color(0xFF38BDF8),
                        Color(0xFFE879F9),
                    )
                )
            )
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = version,
            color = Color(0xFF0A1224),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun AboutHorizonDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }
    var isChecking by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF161E33),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
            ) {
                // Header: Logo + Title + Version Pill (matching screenshot layout)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_horizon_weather_logo),
                        contentDescription = "Horizon Weather Logo",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(11.dp)),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Horizon Weather",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            VersionPill(version = "v$currentVersion")
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Version $currentVersion",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Displays dynamic illustrated weather forecasts, 10-day and hourly outlooks, live precipitation radar, severe weather alerts, air quality, and pollen levels on your Android device and home screen widgets.",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Privacy: Your saved locations, settings, and GPS coordinates are stored only on this device and are used solely to fetch weather forecasts directly from Open-Meteo, Windy, and OpenStreetMap.",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Data Sources: Weather & Tree/Grass/Weed Pollen provided by Open-Meteo; live interactive radar by Windy; reverse geocoding by OpenStreetMap.",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Manual GitHub Update Check button (only checks when user taps)
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .clickable(enabled = !isChecking) {
                            isChecking = true
                            updateResult = null
                            scope.launch {
                                updateResult = GitHubUpdateChecker.checkLatestRelease(currentVersion)
                                isChecking = false
                            }
                        },
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                color = Color(0xFF4FC3F7),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Text(
                                text = "Check for Updates",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // Update check result banner
                when (val res = updateResult) {
                    is UpdateCheckResult.UpToDate -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "You're up to date (${res.currentVersion}).",
                            color = Color(0xFF4CD97B),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    is UpdateCheckResult.NoReleasesYet -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No GitHub releases published yet (current: v${res.currentVersion}).",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                        )
                    }
                    is UpdateCheckResult.Error -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Update check failed: ${res.message}",
                            color = Color(0xFFFF8A80),
                            fontSize = 12.sp,
                        )
                    }
                    is UpdateCheckResult.UpdateAvailable -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        InAppUpdateActionCard(update = res)
                    }
                    null -> Unit
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = "Close",
                        color = Color(0xFF4FC3F7),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationModeOptionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Color(0x3339C4F0) else Color.White.copy(alpha = 0.07f),
        border = BorderStroke(
            1.dp,
            if (selected) Color(0xFF7CE8FF).copy(alpha = 0.75f) else Color.White.copy(alpha = 0.16f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                )
            }
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) Color(0xFF7CE8FF) else Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CitySearchDialog(
    query: String,
    results: List<SavedLocation>,
    isSearching: Boolean,
    savedLocations: List<SavedLocation>,
    onQueryChange: (String) -> Unit,
    onPick: (SavedLocation) -> Unit,
    onUseGps: () -> Unit,
    onPickCoordinates: (Double, Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val parsedCoords = remember(query) {
        val parts = query.split(",", " ").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size == 2) {
            val lat = parts[0].toDoubleOrNull()
            val lon = parts[1].toDoubleOrNull()
            if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                lat to lon
            } else {
                null
            }
        } else {
            null
        }
    }

    val context = LocalContext.current
    val appVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.1"
        }.getOrDefault("1.0.1")
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF0E2544),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Location & Search",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Use GPS button
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0x3339C4F0),
                    border = BorderStroke(1.dp, Color(0xFF7CE8FF).copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onUseGps),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = Color(0xFF7CE8FF),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Use My Current Location",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "GPS with automatic network fallback",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("City, postcode, or lat, lon...", color = Color.White.copy(alpha = 0.5f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF7CE8FF),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (parsedCoords != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPickCoordinates(parsedCoords.first, parsedCoords.second) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFFFFD54F),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Use coordinates (${parsedCoords.first}, ${parsedCoords.second})",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isSearching) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Color(0xFF7CE8FF), strokeWidth = 2.5.dp)
                    }
                } else {
                    val displayList = if (query.trim().length >= 2) results else savedLocations
                    val header = if (query.trim().length >= 2) "Search results (Open-Meteo)" else "Saved cities"
                    Text(
                        text = header,
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    displayList.forEach { loc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPick(loc) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF7CE8FF),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(text = loc.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                if (loc.region.isNotBlank()) {
                                    Text(text = loc.region, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Mostly Cloudy", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun WeatherScreenCloudyPreview() {
    HorizonWeatherTheme {
        WeatherScreenContent(
            state = WeatherUiState(
                snapshot = DemoWeatherFactory.snapshotFor(WeatherCondition.MOSTLY_CLOUDY),
                demoCondition = WeatherCondition.MOSTLY_CLOUDY,
            ),
            onSelectLive = {},
            onSelectDemo = {},
            onToggleUnit = {},
            onRefresh = {},
            onSelectLocation = {},
            onOpenSearch = {},
            onCloseSearch = {},
            onSearchQueryChange = {},
            onPickSearchResult = {},
        )
    }
}

@Preview(name = "Golden Hour", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun WeatherScreenSunsetPreview() {
    HorizonWeatherTheme {
        WeatherScreenContent(
            state = WeatherUiState(
                snapshot = DemoWeatherFactory.snapshotFor(WeatherCondition.GOLDEN_HOUR),
                demoCondition = WeatherCondition.GOLDEN_HOUR,
            ),
            onSelectLive = {},
            onSelectDemo = {},
            onToggleUnit = {},
            onRefresh = {},
            onSelectLocation = {},
            onOpenSearch = {},
            onCloseSearch = {},
            onSearchQueryChange = {},
            onPickSearchResult = {},
        )
    }
}

@Preview(name = "Thunderstorm", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun WeatherScreenStormPreview() {
    HorizonWeatherTheme {
        WeatherScreenContent(
            state = WeatherUiState(
                snapshot = DemoWeatherFactory.snapshotFor(WeatherCondition.THUNDERSTORM),
                demoCondition = WeatherCondition.THUNDERSTORM,
            ),
            onSelectLive = {},
            onSelectDemo = {},
            onToggleUnit = {},
            onRefresh = {},
            onSelectLocation = {},
            onOpenSearch = {},
            onCloseSearch = {},
            onSearchQueryChange = {},
            onPickSearchResult = {},
        )
    }
}

@Preview(name = "Clear Night", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun WeatherScreenNightPreview() {
    HorizonWeatherTheme {
        WeatherScreenContent(
            state = WeatherUiState(
                snapshot = DemoWeatherFactory.snapshotFor(WeatherCondition.CLEAR_NIGHT),
                demoCondition = WeatherCondition.CLEAR_NIGHT,
            ),
            onSelectLive = {},
            onSelectDemo = {},
            onToggleUnit = {},
            onRefresh = {},
            onSelectLocation = {},
            onOpenSearch = {},
            onCloseSearch = {},
            onSearchQueryChange = {},
            onPickSearchResult = {},
        )
    }
}
