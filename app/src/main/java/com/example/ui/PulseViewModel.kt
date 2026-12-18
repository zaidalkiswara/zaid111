package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.UsageStatsRepository
import com.example.model.AppThemeMode
import com.example.model.AppUsageSummary
import com.example.model.DateRangePreset
import com.example.model.DateRangeSelection
import com.example.model.DayDate
import com.example.model.ManageableAppItem
import com.example.model.UsageChartBar
import com.example.model.UsageDashboardSnapshot
import com.example.model.YAxisScale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface PulseUiState {
    data object PermissionRequired : PulseUiState
    data object Loading : PulseUiState
    data class Ready(
        val snapshot: UsageDashboardSnapshot,
        val transitionKey: String,
        val transitionDirection: Int = 0, // -1 = back in time, +1 = forward, 0 = preset switch
        val isRefreshing: Boolean = false
    ) : PulseUiState
    data class Error(val message: String) : PulseUiState
}

class PulseViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("pulse_prefs", Context.MODE_PRIVATE)
    private val repository = UsageStatsRepository(application.applicationContext)

    private val _themeMode = MutableStateFlow(loadSavedTheme())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _hiddenPackages = MutableStateFlow(loadHiddenPackages())
    val hiddenPackages: StateFlow<Set<String>> = _hiddenPackages.asStateFlow()

    private val _manageableApps = MutableStateFlow<List<ManageableAppItem>>(emptyList())
    val manageableApps: StateFlow<List<ManageableAppItem>> = _manageableApps.asStateFlow()

    private val _hasPermission = MutableStateFlow(repository.hasUsagePermission())
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    private val _selectedRange = MutableStateFlow<DateRangeSelection>(
        DateRangeSelection.Preset(DateRangePreset.ONE_WEEK, DayDate.today())
    )
    val selectedRange: StateFlow<DateRangeSelection> = _selectedRange.asStateFlow()

    private val _uiState = MutableStateFlow<PulseUiState>(PulseUiState.Loading)
    val uiState: StateFlow<PulseUiState> = _uiState.asStateFlow()

    private val _appCharts = MutableStateFlow<Map<String, Pair<YAxisScale, List<UsageChartBar>>>>(emptyMap())
    val appCharts: StateFlow<Map<String, Pair<YAxisScale, List<UsageChartBar>>>> = _appCharts.asStateFlow()

    private var lastDirection = 0
    private var lastLoadedAtMs = 0L
    private var lastLoadedRange: DateRangeSelection? = null
    private var lastLoadedToday: DayDate? = null
    private var lastLoadedPermitted = false

    init {
        repository.setUserHiddenPackages(_hiddenPackages.value)
        refreshUsageData(forceRefresh = false)
    }

    fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun loadManageableApps(forceReload: Boolean = false) {
        if (!forceReload && _manageableApps.value.isNotEmpty()) return
        viewModelScope.launch {
            _manageableApps.value = runCatching {
                repository.loadManageableApps()
            }.getOrDefault(emptyList())
        }
    }

    fun toggleHiddenApp(packageName: String) {
        val current = _hiddenPackages.value
        val updated = if (packageName in current) current - packageName else current + packageName
        _hiddenPackages.value = updated
        prefs.edit().putStringSet(KEY_HIDDEN_PACKAGES, updated.toSet()).apply()
        repository.setUserHiddenPackages(updated)
        refreshUsageData(forceRefresh = true)
    }

    fun refreshUsageData(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val permitted = repository.hasUsagePermission()
            _hasPermission.value = permitted
            if (!permitted) {
                lastLoadedPermitted = false
                _uiState.value = PulseUiState.PermissionRequired
                return@launch
            }

            val activeSelection = _selectedRange.value
            val today = DayDate.today()
            val nowMs = System.currentTimeMillis()
            val currentState = _uiState.value

            if (!forceRefresh &&
                lastLoadedPermitted &&
                currentState is PulseUiState.Ready &&
                activeSelection == lastLoadedRange &&
                today == lastLoadedToday &&
                (nowMs - lastLoadedAtMs) < RESUME_REFRESH_SKIP_MS
            ) {
                return@launch
            }

            if (currentState is PulseUiState.Ready) {
                _uiState.value = currentState.copy(isRefreshing = true)
            } else {
                _uiState.value = PulseUiState.Loading
            }

            try {
                val snapshot = repository.loadDashboard(activeSelection, forceRefresh = forceRefresh)
                val key = buildTransitionKey(activeSelection)
                if (forceRefresh) {
                    _appCharts.value = emptyMap()
                }
                lastLoadedAtMs = System.currentTimeMillis()
                lastLoadedRange = activeSelection
                lastLoadedToday = today
                lastLoadedPermitted = true
                _uiState.value = PulseUiState.Ready(
                    snapshot = snapshot,
                    transitionKey = key,
                    transitionDirection = lastDirection,
                    isRefreshing = false
                )
            } catch (t: Throwable) {
                _uiState.value = PulseUiState.Error(
                    t.localizedMessage ?: "Unable to read device usage stats."
                )
            }
        }
    }

    fun ensureAppChartLoaded(packageName: String) {
        val ready = _uiState.value as? PulseUiState.Ready ?: return
        val chartKey = appChartKey(ready.transitionKey, packageName)
        if (_appCharts.value.containsKey(chartKey)) return
        val activeSelection = _selectedRange.value
        viewModelScope.launch {
            val chart = runCatching {
                repository.loadAppChart(packageName, activeSelection)
            }.getOrNull() ?: return@launch
            _appCharts.value = _appCharts.value + (chartKey to chart)
        }
    }

    fun selectPreset(preset: DateRangePreset) {
        if (preset == DateRangePreset.CUSTOM) return
        val currentAnchor = _selectedRange.value.endDate()
        val today = DayDate.today()
        val clampedAnchor = if (currentAnchor > today) today else currentAnchor
        lastDirection = 0
        _selectedRange.value = DateRangeSelection.Preset(preset, clampedAnchor)
        refreshUsageData(forceRefresh = false)
    }

    fun shiftDate(deltaDays: Int) {
        val shifted = _selectedRange.value.shiftedBy(deltaDays, DayDate.today())
        if (shifted == _selectedRange.value) return
        lastDirection = deltaDays.coerceIn(-1, 1)
        _selectedRange.value = shifted
        refreshUsageData(forceRefresh = false)
    }

    fun selectCustomRange(startDate: DayDate, endDate: DayDate) {
        val orderedStart = minOf(startDate, endDate)
        val orderedEnd = maxOf(startDate, endDate)
        lastDirection = 0
        _selectedRange.value = DateRangeSelection.Custom(orderedStart, orderedEnd)
        refreshUsageData(forceRefresh = false)
    }

    fun findAppSummary(packageName: String): AppUsageSummary? {
        val state = _uiState.value as? PulseUiState.Ready ?: return null
        return state.snapshot.apps.firstOrNull { it.packageName == packageName }
    }

    private fun loadSavedTheme(): AppThemeMode {
        val saved = prefs.getString(KEY_THEME_MODE, AppThemeMode.LIGHT.name)
        return runCatching { AppThemeMode.valueOf(saved ?: AppThemeMode.LIGHT.name) }
            .getOrDefault(AppThemeMode.LIGHT)
    }

    private fun loadHiddenPackages(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN_PACKAGES, emptySet())?.toSet() ?: emptySet()

    private fun buildTransitionKey(selection: DateRangeSelection): String {
        return when (selection) {
            is DateRangeSelection.Preset ->
                "${selection.preset.name}_${selection.anchorEndDate.year}_${selection.anchorEndDate.month}_${selection.anchorEndDate.dayOfMonth}"
            is DateRangeSelection.Custom ->
                "CUSTOM_${selection.startDate}_${selection.endDate}"
        }
    }

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_HIDDEN_PACKAGES = "hidden_packages"
        private const val RESUME_REFRESH_SKIP_MS = 60_000L

        fun appChartKey(transitionKey: String, packageName: String): String =
            "${transitionKey}_$packageName"
    }
}
