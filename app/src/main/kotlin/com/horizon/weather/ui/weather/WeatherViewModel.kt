package com.horizon.weather.ui.weather

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import com.horizon.weather.data.BackupPreview
import com.horizon.weather.data.BackupRestoreScope
import com.horizon.weather.data.DemoWeatherFactory
import com.horizon.weather.data.DeviceLocationProvider
import com.horizon.weather.data.LayoutPreset
import com.horizon.weather.data.LocationMode
import com.horizon.weather.data.OpenMeteoRepository
import com.horizon.weather.data.WeatherPreferences
import com.horizon.weather.model.DetailTileId
import com.horizon.weather.model.HolidayCategory
import com.horizon.weather.model.OutdoorTileId
import com.horizon.weather.model.SavedLocation
import com.horizon.weather.model.SeasonalEvent
import com.horizon.weather.model.TempUnit
import com.horizon.weather.model.WeatherCardId
import com.horizon.weather.model.WeatherCondition
import com.horizon.weather.model.WeatherSnapshot
import com.horizon.weather.model.WindUnit
import com.horizon.weather.widget.MorningSummaryScheduler
import com.horizon.weather.widget.WidgetRefreshScheduler
import com.horizon.weather.widget.updateAllHorizonWidgets
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WeatherUiState(
    val snapshot: WeatherSnapshot = DemoWeatherFactory.snapshotFor(WeatherCondition.MOSTLY_CLOUDY),
    val savedLocations: List<SavedLocation> = emptyList(),
    val selectedLocationIndex: Int = 0,
    val isDemoMode: Boolean = false,
    val demoCondition: WeatherCondition = WeatherCondition.MOSTLY_CLOUDY,
    val devAnimationBarEnabled: Boolean = false,
    val animationOverride: WeatherCondition? = null,
    val isNightOverride: Boolean? = null,
    val seasonalDecorEnabled: Boolean = true,
    val fullScreenWeatherEffects: Boolean = false,
    val cardOrder: List<WeatherCardId> = WeatherCardId.defaultOrder,
    val hiddenCards: Set<WeatherCardId> = emptySet(),
    val tabletLeftCards: List<WeatherCardId> = WeatherPreferences.defaultTabletLeftCards,
    val tabletRightCards: List<WeatherCardId> = WeatherPreferences.defaultTabletRightCards,
    val detailTileOrder: List<DetailTileId> = DetailTileId.defaultOrder,
    val hiddenDetailTiles: Set<DetailTileId> = emptySet(),
    val outdoorTileOrder: List<OutdoorTileId> = OutdoorTileId.defaultOrder,
    val hiddenOutdoorTiles: Set<OutdoorTileId> = emptySet(),
    val isLayoutLocked: Boolean = true,
    val layoutPresets: List<LayoutPreset> = emptyList(),
    val enabledHolidayCategories: Set<HolidayCategory> = HolidayCategory.entries.toSet(),
    val seasonalOverride: SeasonalEvent? = null,
    val windOverrideKmh: Int? = null,
    val frostOverride: Boolean = false,
    val locationMode: LocationMode = LocationMode.AUTOMATIC,
    val widgetLocation: SavedLocation? = null,
    val refreshIntervalMinutes: Int = 30,
    val widgetShowClock: Boolean = true,
    val widgetTextScale: Float = 1.0f,
    val widgetBgAlpha: Float = 0f,
    val unit: TempUnit = TempUnit.CELSIUS,
    val windUnit: WindUnit = WindUnit.KMH,
    val alertNotificationsEnabled: Boolean = false,
    val majorWarningsEnabled: Boolean = false,
    val everydayAlertsEnabled: Boolean = false,
    val morningSummaryEnabled: Boolean = false,
    val morningSummaryHour: Int = 7,
    val morningSummaryMinute: Int = 30,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isOptionsOpen: Boolean = false,
    val isSearchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<SavedLocation> = emptyList(),
    val isSearching: Boolean = false,
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = OpenMeteoRepository()
    private val locationProvider = DeviceLocationProvider(application)
    private val _uiState = MutableStateFlow(WeatherUiState())
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        val savedLocations = WeatherPreferences.loadLocations(application)
        val savedSnapshot = WeatherPreferences.loadSnapshotOrNull(application)
        val savedMode = WeatherPreferences.loadLocationMode(application)
        val savedUnit = WeatherPreferences.loadTempUnit(application)
        val savedWindUnit = WeatherPreferences.loadWindUnit(application)
        val savedWidgetLoc = WeatherPreferences.loadWidgetLocation(application)
        val savedInterval = WeatherPreferences.loadRefreshIntervalMinutes(application)
        val savedDevBar = WeatherPreferences.loadDevAnimationBarEnabled(application)
        val savedSeasonalDecor = WeatherPreferences.loadSeasonalDecorEnabled(application)
        val savedFullScreenFx = WeatherPreferences.loadFullScreenWeatherEffects(application)
        val savedCardOrder = WeatherPreferences.loadCardOrder(application)
        val savedHiddenCards = WeatherPreferences.loadHiddenCards(application)
        val (savedTabletLeft, savedTabletRight) = WeatherPreferences.loadTabletColumns(application)
        val savedDetailTileOrder = WeatherPreferences.loadDetailTileOrder(application)
        val savedHiddenDetailTiles = WeatherPreferences.loadHiddenDetailTiles(application)
        val savedOutdoorTileOrder = WeatherPreferences.loadOutdoorTileOrder(application)
        val savedHiddenOutdoorTiles = WeatherPreferences.loadHiddenOutdoorTiles(application)
        val savedLayoutLocked = WeatherPreferences.loadLayoutLocked(application)
        val savedLayoutPresets = WeatherPreferences.loadLayoutPresets(application)
        val savedHolidayCategories = WeatherPreferences.loadEnabledHolidayCategories(application)
        val savedMajorWarnings = WeatherPreferences.loadMajorWarningsEnabled(application)
        val savedEverydayAlerts = WeatherPreferences.loadEverydayAlertsEnabled(application)
        val savedAlertNotifs = savedMajorWarnings || savedEverydayAlerts
        val savedMorningEnabled = WeatherPreferences.loadMorningSummaryEnabled(application)
        val savedMorningHour = WeatherPreferences.loadMorningSummaryHour(application)
        val savedMorningMinute = WeatherPreferences.loadMorningSummaryMinute(application)
        val savedShowClock = WeatherPreferences.loadWidgetShowClock(application)
        val savedTextScale = WeatherPreferences.loadWidgetTextScale(application)
        val savedBgAlpha = WeatherPreferences.loadWidgetBgAlpha(application)

        _uiState.update {
            it.copy(
                snapshot = savedSnapshot ?: it.snapshot,
                savedLocations = savedLocations,
                locationMode = savedMode,
                unit = savedUnit,
                windUnit = savedWindUnit,
                widgetLocation = savedWidgetLoc,
                refreshIntervalMinutes = savedInterval,
                devAnimationBarEnabled = savedDevBar,
                seasonalDecorEnabled = savedSeasonalDecor,
                fullScreenWeatherEffects = savedFullScreenFx,
                cardOrder = savedCardOrder,
                hiddenCards = savedHiddenCards,
                tabletLeftCards = savedTabletLeft,
                tabletRightCards = savedTabletRight,
                detailTileOrder = savedDetailTileOrder,
                hiddenDetailTiles = savedHiddenDetailTiles,
                outdoorTileOrder = savedOutdoorTileOrder,
                hiddenOutdoorTiles = savedHiddenOutdoorTiles,
                isLayoutLocked = savedLayoutLocked,
                layoutPresets = savedLayoutPresets,
                enabledHolidayCategories = savedHolidayCategories,
                alertNotificationsEnabled = savedAlertNotifs,
                majorWarningsEnabled = savedMajorWarnings,
                everydayAlertsEnabled = savedEverydayAlerts,
                morningSummaryEnabled = savedMorningEnabled,
                morningSummaryHour = savedMorningHour,
                morningSummaryMinute = savedMorningMinute,
                widgetShowClock = savedShowClock,
                widgetTextScale = savedTextScale,
                widgetBgAlpha = savedBgAlpha,
                isDemoMode = false,
            )
        }

        // Ensure background widget auto-refresh is scheduled on first launch without resetting active timers
        WidgetRefreshScheduler.schedule(
            context = application,
            intervalMinutes = savedInterval,
            policy = ExistingPeriodicWorkPolicy.KEEP,
        )
        if (savedMorningEnabled) {
            MorningSummaryScheduler.schedule(application)
        }

        if (savedLocations.isEmpty() || savedMode == LocationMode.AUTOMATIC) {
            val hasPerm =
                ContextCompat.checkSelfPermission(application, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(application, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            locateByGps(hasPermission = hasPerm)
        } else {
            refreshLiveWeather()
        }
    }

    fun openOptions() {
        _uiState.update { it.copy(isOptionsOpen = true) }
    }

    fun closeOptions() {
        _uiState.update { it.copy(isOptionsOpen = false) }
    }

    fun setLocationMode(mode: LocationMode, hasPermission: Boolean) {
        WeatherPreferences.saveLocationMode(getApplication(), mode)
        _uiState.update { it.copy(locationMode = mode) }
        if (mode == LocationMode.AUTOMATIC) {
            locateByGps(hasPermission)
        }
    }

    fun setRefreshInterval(minutes: Int) {
        WeatherPreferences.saveRefreshIntervalMinutes(getApplication(), minutes)
        WidgetRefreshScheduler.schedule(getApplication(), minutes)
        _uiState.update { it.copy(refreshIntervalMinutes = minutes) }
    }

    fun toggleDevAnimationBar() {
        val next = !_uiState.value.devAnimationBarEnabled
        WeatherPreferences.saveDevAnimationBarEnabled(getApplication(), next)
        _uiState.update {
            it.copy(
                devAnimationBarEnabled = next,
                animationOverride = if (next) it.animationOverride else null,
                isNightOverride = if (next) it.isNightOverride else null,
                seasonalOverride = if (next) it.seasonalOverride else null,
                windOverrideKmh = if (next) it.windOverrideKmh else null,
                frostOverride = if (next) it.frostOverride else false,
            )
        }
    }

    fun toggleSeasonalDecor() {
        val next = !_uiState.value.seasonalDecorEnabled
        WeatherPreferences.saveSeasonalDecorEnabled(getApplication(), next)
        _uiState.update { it.copy(seasonalDecorEnabled = next) }
    }

    fun toggleFullScreenWeatherEffects() {
        val next = !_uiState.value.fullScreenWeatherEffects
        WeatherPreferences.saveFullScreenWeatherEffects(getApplication(), next)
        _uiState.update { it.copy(fullScreenWeatherEffects = next) }
    }

    fun toggleLayoutLocked() {
        val next = !_uiState.value.isLayoutLocked
        WeatherPreferences.saveLayoutLocked(getApplication(), next)
        _uiState.update { it.copy(isLayoutLocked = next) }
    }

    fun toggleCardVisibility(card: WeatherCardId) {
        if (_uiState.value.isLayoutLocked) return
        val current = _uiState.value.hiddenCards
        val next = if (card in current) current - card else current + card
        WeatherPreferences.saveHiddenCards(getApplication(), next)
        _uiState.update { it.copy(hiddenCards = next) }
    }

    fun moveCard(fromIndex: Int, toIndex: Int) {
        if (_uiState.value.isLayoutLocked) return
        val current = _uiState.value.cardOrder.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        WeatherPreferences.saveCardOrder(getApplication(), current)
        _uiState.update { it.copy(cardOrder = current) }
    }

    fun toggleDetailTileVisibility(tile: DetailTileId) {
        if (_uiState.value.isLayoutLocked) return
        val current = _uiState.value.hiddenDetailTiles
        val next = if (tile in current) current - tile else current + tile
        WeatherPreferences.saveHiddenDetailTiles(getApplication(), next)
        _uiState.update { it.copy(hiddenDetailTiles = next) }
    }

    fun moveDetailTile(fromIndex: Int, toIndex: Int) {
        if (_uiState.value.isLayoutLocked) return
        val current = _uiState.value.detailTileOrder.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        WeatherPreferences.saveDetailTileOrder(getApplication(), current)
        _uiState.update { it.copy(detailTileOrder = current) }
    }

    fun moveTabletCard(
        card: WeatherCardId,
        toRightColumn: Boolean,
        targetCard: WeatherCardId?,
        insertAfter: Boolean,
    ) {
        if (_uiState.value.isLayoutLocked) return
        if (card == WeatherCardId.WEATHER_BRIEF) return
        val left = _uiState.value.tabletLeftCards.toMutableList()
        val right = _uiState.value.tabletRightCards.toMutableList()
        left.remove(card)
        right.remove(card)
        val dest = if (toRightColumn) right else left
        if (targetCard == null || targetCard == card) {
            dest.add(card)
        } else {
            val idx = dest.indexOf(targetCard)
            if (idx < 0) {
                dest.add(card)
            } else {
                val insertAt = (if (insertAfter) idx + 1 else idx).coerceIn(0, dest.size)
                dest.add(insertAt, card)
            }
        }
        WeatherPreferences.saveTabletColumns(getApplication(), left, right)
        _uiState.update { it.copy(tabletLeftCards = left, tabletRightCards = right) }
    }

    fun nudgeTabletCard(card: WeatherCardId, moveUp: Boolean) {
        if (_uiState.value.isLayoutLocked) return
        val left = _uiState.value.tabletLeftCards.toMutableList()
        val right = _uiState.value.tabletRightCards.toMutableList()
        val list = if (card in left) left else if (card in right) right else return
        val idx = list.indexOf(card)
        val target = if (moveUp) idx - 1 else idx + 1
        if (target !in list.indices) return
        list.removeAt(idx)
        list.add(target, card)
        WeatherPreferences.saveTabletColumns(getApplication(), left, right)
        _uiState.update { it.copy(tabletLeftCards = left, tabletRightCards = right) }
    }

    fun toggleOutdoorTileVisibility(tile: OutdoorTileId) {
        if (_uiState.value.isLayoutLocked) return
        val current = _uiState.value.hiddenOutdoorTiles
        val next = if (tile in current) current - tile else current + tile
        WeatherPreferences.saveHiddenOutdoorTiles(getApplication(), next)
        _uiState.update { it.copy(hiddenOutdoorTiles = next) }
    }

    fun moveOutdoorTile(fromIndex: Int, toIndex: Int) {
        if (_uiState.value.isLayoutLocked) return
        val current = _uiState.value.outdoorTileOrder.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        WeatherPreferences.saveOutdoorTileOrder(getApplication(), current)
        _uiState.update { it.copy(outdoorTileOrder = current) }
    }

    fun resetCardLayout() {
        if (_uiState.value.isLayoutLocked) return
        WeatherPreferences.resetCardLayout(getApplication())
        _uiState.update {
            it.copy(
                cardOrder = WeatherCardId.defaultOrder,
                hiddenCards = emptySet(),
                tabletLeftCards = WeatherPreferences.defaultTabletLeftCards,
                tabletRightCards = WeatherPreferences.defaultTabletRightCards,
                detailTileOrder = DetailTileId.defaultOrder,
                hiddenDetailTiles = emptySet(),
                outdoorTileOrder = OutdoorTileId.defaultOrder,
                hiddenOutdoorTiles = emptySet(),
            )
        }
    }

    fun setMorningSummaryEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        WeatherPreferences.saveMorningSummaryEnabled(app, enabled)
        _uiState.update { it.copy(morningSummaryEnabled = enabled) }
        if (enabled) {
            MorningSummaryScheduler.schedule(app)
        } else {
            MorningSummaryScheduler.cancel(app)
        }
    }

    fun toggleMorningSummary() {
        setMorningSummaryEnabled(!_uiState.value.morningSummaryEnabled)
    }

    fun setMorningSummaryTime(hour: Int, minute: Int) {
        val app = getApplication<Application>()
        WeatherPreferences.saveMorningSummaryTime(app, hour, minute)
        _uiState.update { it.copy(morningSummaryHour = hour, morningSummaryMinute = minute) }
        if (_uiState.value.morningSummaryEnabled) {
            MorningSummaryScheduler.schedule(app)
        }
    }

    fun saveLayoutPreset(name: String) {
        val updated = WeatherPreferences.saveCurrentAsLayoutPreset(getApplication(), name)
        _uiState.update { it.copy(layoutPresets = updated) }
    }

    fun applyLayoutPreset(presetId: String) {
        val app = getApplication<Application>()
        if (WeatherPreferences.applyLayoutPreset(app, presetId)) {
            val (tLeft, tRight) = WeatherPreferences.loadTabletColumns(app)
            _uiState.update {
                it.copy(
                    cardOrder = WeatherPreferences.loadCardOrder(app),
                    hiddenCards = WeatherPreferences.loadHiddenCards(app),
                    tabletLeftCards = tLeft,
                    tabletRightCards = tRight,
                    detailTileOrder = WeatherPreferences.loadDetailTileOrder(app),
                    hiddenDetailTiles = WeatherPreferences.loadHiddenDetailTiles(app),
                    outdoorTileOrder = WeatherPreferences.loadOutdoorTileOrder(app),
                    hiddenOutdoorTiles = WeatherPreferences.loadHiddenOutdoorTiles(app),
                )
            }
        }
    }

    fun deleteLayoutPreset(presetId: String) {
        val updated = WeatherPreferences.deleteLayoutPreset(getApplication(), presetId)
        _uiState.update { it.copy(layoutPresets = updated) }
    }

    fun exportSettingsBackup(): String {
        return WeatherPreferences.exportSettingsBackupJson(getApplication())
    }

    fun inspectSettingsBackup(rawJson: String): Result<BackupPreview> {
        return WeatherPreferences.inspectSettingsBackupJson(rawJson)
    }

    fun importSettingsBackup(
        rawJson: String,
        scope: BackupRestoreScope = BackupRestoreScope.EVERYTHING,
    ): Result<Unit> {
        val app = getApplication<Application>()
        val result = WeatherPreferences.importSettingsBackupJson(app, rawJson, scope)
        if (result.isSuccess) {
            syncAllStateFromPreferences(app)
        }
        return result
    }

    fun resetAllSettings() {
        val app = getApplication<Application>()
        WeatherPreferences.resetAllSettings(app)
        MorningSummaryScheduler.cancel(app)
        syncAllStateFromPreferences(app)
    }

    private fun syncAllStateFromPreferences(app: Application) {
        val savedLocations = WeatherPreferences.loadLocations(app)
        val savedMajor = WeatherPreferences.loadMajorWarningsEnabled(app)
        val savedEveryday = WeatherPreferences.loadEverydayAlertsEnabled(app)
        val savedMorningEnabled = WeatherPreferences.loadMorningSummaryEnabled(app)
        val (tLeft, tRight) = WeatherPreferences.loadTabletColumns(app)
        _uiState.update {
            it.copy(
                locationMode = WeatherPreferences.loadLocationMode(app),
                savedLocations = savedLocations,
                selectedLocationIndex = 0.coerceAtMost((savedLocations.size - 1).coerceAtLeast(0)),
                widgetLocation = WeatherPreferences.loadWidgetLocation(app),
                unit = WeatherPreferences.loadTempUnit(app),
                windUnit = WeatherPreferences.loadWindUnit(app),
                refreshIntervalMinutes = WeatherPreferences.loadRefreshIntervalMinutes(app),
                widgetShowClock = WeatherPreferences.loadWidgetShowClock(app),
                widgetTextScale = WeatherPreferences.loadWidgetTextScale(app),
                widgetBgAlpha = WeatherPreferences.loadWidgetBgAlpha(app),
                seasonalDecorEnabled = WeatherPreferences.loadSeasonalDecorEnabled(app),
                enabledHolidayCategories = WeatherPreferences.loadEnabledHolidayCategories(app),
                fullScreenWeatherEffects = WeatherPreferences.loadFullScreenWeatherEffects(app),
                majorWarningsEnabled = savedMajor,
                everydayAlertsEnabled = savedEveryday,
                alertNotificationsEnabled = savedMajor || savedEveryday,
                morningSummaryEnabled = savedMorningEnabled,
                morningSummaryHour = WeatherPreferences.loadMorningSummaryHour(app),
                morningSummaryMinute = WeatherPreferences.loadMorningSummaryMinute(app),
                cardOrder = WeatherPreferences.loadCardOrder(app),
                hiddenCards = WeatherPreferences.loadHiddenCards(app),
                tabletLeftCards = tLeft,
                tabletRightCards = tRight,
                detailTileOrder = WeatherPreferences.loadDetailTileOrder(app),
                hiddenDetailTiles = WeatherPreferences.loadHiddenDetailTiles(app),
                outdoorTileOrder = WeatherPreferences.loadOutdoorTileOrder(app),
                hiddenOutdoorTiles = WeatherPreferences.loadHiddenOutdoorTiles(app),
                isLayoutLocked = WeatherPreferences.loadLayoutLocked(app),
                layoutPresets = WeatherPreferences.loadLayoutPresets(app),
            )
        }
        WidgetRefreshScheduler.schedule(app, WeatherPreferences.loadRefreshIntervalMinutes(app))
        if (savedMorningEnabled) {
            MorningSummaryScheduler.schedule(app)
        } else {
            MorningSummaryScheduler.cancel(app)
        }
        viewModelScope.launch {
            updateAllHorizonWidgets(app)
        }
    }

    fun toggleHolidayCategory(category: HolidayCategory) {
        val current = _uiState.value.enabledHolidayCategories
        val next = if (category in current) current - category else current + category
        WeatherPreferences.saveEnabledHolidayCategories(getApplication(), next)
        _uiState.update { it.copy(enabledHolidayCategories = next) }
    }

    fun setSeasonalOverride(event: SeasonalEvent?) {
        _uiState.update { it.copy(seasonalOverride = event) }
    }

    fun setWindOverride(kmh: Int?) {
        _uiState.update { it.copy(windOverrideKmh = kmh) }
    }

    fun toggleFrostOverride() {
        _uiState.update { it.copy(frostOverride = !it.frostOverride) }
    }

    fun setAnimationOverride(condition: WeatherCondition?) {
        _uiState.update {
            it.copy(
                animationOverride = condition,
                isNightOverride = if (condition == null) null else it.isNightOverride,
            )
        }
    }

    fun toggleNightOverride() {
        _uiState.update { state ->
            val currentIsNight = state.isNightOverride ?: !state.snapshot.isDay
            state.copy(isNightOverride = !currentIsNight)
        }
    }

    fun toggleWidgetShowClock() {
        val next = !_uiState.value.widgetShowClock
        WeatherPreferences.saveWidgetShowClock(getApplication(), next)
        _uiState.update { it.copy(widgetShowClock = next) }
        viewModelScope.launch {
            updateAllHorizonWidgets(getApplication())
        }
    }

    fun setWidgetTextScale(scale: Float) {
        WeatherPreferences.saveWidgetTextScale(getApplication(), scale)
        _uiState.update { it.copy(widgetTextScale = scale) }
        viewModelScope.launch {
            updateAllHorizonWidgets(getApplication())
        }
    }

    fun setWidgetBgAlpha(alpha: Float) {
        WeatherPreferences.saveWidgetBgAlpha(getApplication(), alpha)
        _uiState.update { it.copy(widgetBgAlpha = alpha) }
        viewModelScope.launch {
            updateAllHorizonWidgets(getApplication())
        }
    }

    fun setWidgetLocation(location: SavedLocation?) {
        WeatherPreferences.saveWidgetLocation(getApplication(), location)
        _uiState.update { it.copy(widgetLocation = location) }
        viewModelScope.launch {
            if (location != null) {
                runCatching { repository.fetchForecast(location) }
                    .onSuccess { snap -> WeatherPreferences.saveWidgetSnapshot(getApplication(), snap) }
            }
            updateAllHorizonWidgets(getApplication())
        }
    }

    fun removeSavedLocation(index: Int) {
        val current = _uiState.value.savedLocations
        if (index !in current.indices) return
        val removed = current[index]
        val updated = current.toMutableList().apply { removeAt(index) }
        WeatherPreferences.saveLocations(getApplication(), updated)

        // If removed location was pinned to widget, reset widget to follow app
        val widgetLoc = _uiState.value.widgetLocation
        if (widgetLoc != null &&
            widgetLoc.name.equals(removed.name, ignoreCase = true) &&
            widgetLoc.region.equals(removed.region, ignoreCase = true)
        ) {
            WeatherPreferences.saveWidgetLocation(getApplication(), null)
        }

        val nextIdx = _uiState.value.selectedLocationIndex.coerceAtMost((updated.size - 1).coerceAtLeast(0))
        _uiState.update {
            it.copy(
                savedLocations = updated,
                selectedLocationIndex = nextIdx,
                widgetLocation = WeatherPreferences.loadWidgetLocation(getApplication()),
            )
        }
        if (updated.isNotEmpty()) {
            refreshLiveWeather()
        }
    }

    fun selectDemoScene(condition: WeatherCondition) {
        val currentLoc = _uiState.value.savedLocations.getOrNull(_uiState.value.selectedLocationIndex)
        val base = DemoWeatherFactory.snapshotFor(condition)
        val snap = if (currentLoc != null) {
            base.copy(
                locationName = currentLoc.name,
                region = currentLoc.region,
                latitude = currentLoc.latitude,
                longitude = currentLoc.longitude,
            )
        } else {
            base
        }
        _uiState.update {
            it.copy(
                snapshot = snap,
                isDemoMode = true,
                demoCondition = condition,
                isLoading = false,
                errorMessage = null,
            )
        }
        persistAndSyncWidgets(snap)
    }

    fun selectLiveMode() {
        _uiState.update { it.copy(isDemoMode = false, errorMessage = null) }
        if (_uiState.value.savedLocations.isEmpty()) {
            locateByGps(hasPermission = false)
        } else {
            refreshLiveWeather()
        }
    }

    fun selectSavedLocation(index: Int) {
        val locations = _uiState.value.savedLocations
        if (index !in locations.indices) return
        _uiState.update {
            it.copy(
                selectedLocationIndex = index,
                isDemoMode = false,
                errorMessage = null,
            )
        }
        refreshLiveWeather()
    }

    fun refreshIfStale() {
        if (!WeatherPreferences.isSnapshotStale(getApplication())) return
        val state = _uiState.value
        if (state.isLoading || state.isDemoMode) return
        if (state.locationMode == LocationMode.AUTOMATIC) {
            val hasPerm =
                ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            locateByGps(hasPermission = hasPerm)
        } else {
            refreshLiveWeather()
        }
    }

    fun refreshLiveWeather() {
        val state = _uiState.value
        val location = state.savedLocations.getOrNull(state.selectedLocationIndex) ?: return
        val pinnedWidget = state.widgetLocation
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { repository.fetchForecast(location) }
                .onSuccess { snapshot ->
                    _uiState.update {
                        it.copy(
                            snapshot = snapshot,
                            isDemoMode = false,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                    WeatherPreferences.saveSnapshot(getApplication(), snapshot)
                    if (pinnedWidget != null) {
                        val sameAsApp = pinnedWidget.name.equals(location.name, ignoreCase = true) &&
                            pinnedWidget.region.equals(location.region, ignoreCase = true)
                        if (sameAsApp) {
                            WeatherPreferences.saveWidgetSnapshot(getApplication(), snapshot)
                        } else {
                            runCatching { repository.fetchForecast(pinnedWidget) }
                                .onSuccess { freshWidget ->
                                    WeatherPreferences.saveWidgetSnapshot(getApplication(), freshWidget)
                                }
                        }
                    }
                    updateAllHorizonWidgets(getApplication())
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Could not load live weather (${err.localizedMessage ?: "offline"}).",
                        )
                    }
                }
        }
    }

    fun toggleUnit() {
        val next = if (_uiState.value.unit == TempUnit.CELSIUS) TempUnit.FAHRENHEIT else TempUnit.CELSIUS
        WeatherPreferences.saveTempUnit(getApplication(), next)
        _uiState.update { it.copy(unit = next) }
        viewModelScope.launch {
            updateAllHorizonWidgets(getApplication())
        }
    }

    fun setWindUnit(unit: WindUnit) {
        WeatherPreferences.saveWindUnit(getApplication(), unit)
        _uiState.update { it.copy(windUnit = unit) }
        viewModelScope.launch {
            updateAllHorizonWidgets(getApplication())
        }
    }

    fun setAlertNotificationsEnabled(enabled: Boolean) {
        WeatherPreferences.saveAlertNotificationsEnabled(getApplication(), enabled)
        _uiState.update {
            it.copy(
                alertNotificationsEnabled = enabled,
                majorWarningsEnabled = enabled,
                everydayAlertsEnabled = enabled,
            )
        }
    }

    fun setMajorWarningsEnabled(enabled: Boolean) {
        WeatherPreferences.saveMajorWarningsEnabled(getApplication(), enabled)
        _uiState.update {
            it.copy(
                majorWarningsEnabled = enabled,
                alertNotificationsEnabled = enabled || it.everydayAlertsEnabled,
            )
        }
    }

    fun setEverydayAlertsEnabled(enabled: Boolean) {
        WeatherPreferences.saveEverydayAlertsEnabled(getApplication(), enabled)
        _uiState.update {
            it.copy(
                everydayAlertsEnabled = enabled,
                alertNotificationsEnabled = it.majorWarningsEnabled || enabled,
            )
        }
    }

    fun selectAdjacentLocation(delta: Int) {
        val list = _uiState.value.savedLocations
        if (list.size <= 1) return
        val next = (_uiState.value.selectedLocationIndex + delta + list.size) % list.size
        selectSavedLocation(next)
    }

    fun openSearch() {
        _uiState.update { it.copy(isSearchOpen = true, searchQuery = "", searchResults = emptyList()) }
    }

    fun closeSearch() {
        _uiState.update { it.copy(isSearchOpen = false, searchQuery = "", searchResults = emptyList()) }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(320)
            _uiState.update { it.copy(isSearching = true) }
            val results = runCatching { repository.searchCities(query) }.getOrDefault(emptyList())
            _uiState.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun locateByGps(hasPermission: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isSearchOpen = false, errorMessage = null) }
            runCatching { locationProvider.getCurrentLocation(hasPermission) }
                .onSuccess { detected ->
                    addAndSelectLocation(detected)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Could not determine location. Tap search to add a city.",
                        )
                    }
                }
        }
    }

    fun selectManualCoordinates(lat: Double, lon: Double) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isSearchOpen = false, errorMessage = null) }
            val resolved = runCatching { locationProvider.reverseGeocode(lat, lon) }
                .getOrElse {
                    SavedLocation(
                        name = String.format(java.util.Locale.US, "%.2f, %.2f", lat, lon),
                        region = "Manual Coordinates",
                        latitude = lat,
                        longitude = lon,
                    )
                }
            addAndSelectLocation(resolved)
        }
    }

    fun addAndSelectLocation(location: SavedLocation) {
        val current = _uiState.value.savedLocations
        val existingIndex = current.indexOfFirst {
            it.name.equals(location.name, ignoreCase = true) && it.region.equals(location.region, ignoreCase = true)
        }
        val updatedList = if (existingIndex >= 0) current else current + location
        val targetIndex = if (existingIndex >= 0) existingIndex else updatedList.lastIndex
        WeatherPreferences.saveLocations(getApplication(), updatedList)
        _uiState.update {
            it.copy(
                savedLocations = updatedList,
                selectedLocationIndex = targetIndex,
                isSearchOpen = false,
                isDemoMode = false,
            )
        }
        refreshLiveWeather()
    }

    private fun persistAndSyncWidgets(snapshot: WeatherSnapshot) {
        WeatherPreferences.saveSnapshot(getApplication(), snapshot)
        viewModelScope.launch {
            updateAllHorizonWidgets(getApplication())
        }
    }
}
