package id.krl.serpong.ui

import android.app.Application
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.krl.serpong.data.DepartureRecommendation
import id.krl.serpong.data.RecommendationCalculator
import id.krl.serpong.data.ReturnWindow
import id.krl.serpong.data.RoutePlan
import id.krl.serpong.data.ScheduleCalculator
import id.krl.serpong.data.ScheduleRepository
import id.krl.serpong.data.TripItem
import id.krl.serpong.data.TripMode
import id.krl.serpong.data.TripPlanner
import id.krl.serpong.data.SettingsStore
import id.krl.serpong.data.model.ScheduleDocument
import id.krl.serpong.data.model.StationScheduleGroup
import id.krl.serpong.data.model.SyncResult
import id.krl.serpong.widget.SerpongWidget
import id.krl.serpong.worker.SyncScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class MainUiState(
    val mode: TripMode = TripMode.BERANGKAT,
    /** Pilihan stasiun rumah (Serpong, Jurangmangu). */
    val stations: List<StationScheduleGroup> = emptyList(),
    /** Stasiun rumah: stasiun awal saat berangkat, stasiun tujuan saat pulang. */
    val selectedStationCode: String = "SRP",
    val selectedStationName: String = "SERPONG",
    /** Stasiun kerja: stasiun tujuan saat berangkat, stasiun awal saat pulang. */
    val selectedDestinationCode: String = "THB",
    /** Rute dalam urutan perjalanan sesuai [mode]. */
    val routePlan: RoutePlan? = null,
    val trips: List<TripItem> = emptyList(),
    val nextTrip: TripItem? = null,
    val targetArrivalTime: LocalTime = LocalTime.of(7, 0),
    val selectedReturnWindow: ReturnWindow = ReturnWindow.PEAK_EVENING,
    val recommendations: List<DepartureRecommendation> = emptyList(),
    val showPassedTrips: Boolean = false,
    val currentTimeText: String = "",
    val lastUpdatedText: String = "-",
    val isWeekend: Boolean = false,
    val isSyncing: Boolean = false,
    val autoSyncEnabled: Boolean = false,
    val glassTheme: Boolean = true,
    /** Widget meminta pemilih stasiun kerja dibuka. */
    val openPickerRequest: Boolean = false,
    val remoteUrl: String = ""
)

/** Pagi (sebelum 12:00 WIB) -> Berangkat, selebihnya -> Pulang. */
private fun defaultMode(): TripMode =
    if (LocalTime.now(ZoneId.of("Asia/Jakarta")).hour < 12) TripMode.BERANGKAT else TripMode.PULANG

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ScheduleRepository(application)
    private val settings = SettingsStore(application)
    private var cachedDocument: ScheduleDocument? = null

    private val _uiState = MutableStateFlow(
        MainUiState(
            mode = defaultMode(),
            selectedStationCode = settings.selectedStationCode,
            selectedDestinationCode = settings.selectedDestinationCode,
            targetArrivalTime = settings.targetArrivalTime,
            selectedReturnWindow = settings.returnWindow,
            autoSyncEnabled = settings.autoSyncEnabled,
            glassTheme = settings.glassThemeEnabled,
            remoteUrl = settings.remoteUrl,
            isWeekend = ScheduleCalculator.isWeekend()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        loadLocalSchedules()
        startMinuteTicker()
    }

    fun selectMode(mode: TripMode) {
        if (_uiState.value.mode == mode) return
        _uiState.update { it.copy(mode = mode) }
        recomputeSchedules()
    }

    /** Dipanggil saat aplikasi dibuka dari widget. */
    fun handleWidgetLaunch(mode: TripMode?, openPicker: Boolean) {
        _uiState.update {
            it.copy(
                mode = mode ?: it.mode,
                openPickerRequest = openPicker || it.openPickerRequest
            )
        }
        recomputeSchedules()
    }

    fun consumePickerRequest() {
        _uiState.update { it.copy(openPickerRequest = false) }
    }

    /** Stasiun awal/tujuan bisa diubah dari widget saat aplikasi di latar belakang. */
    fun reloadStationPreferences() {
        _uiState.update {
            it.copy(
                selectedStationCode = settings.selectedStationCode,
                selectedDestinationCode = settings.selectedDestinationCode
            )
        }
        recomputeSchedules()
    }

    fun toggleShowPassed() {
        _uiState.update { it.copy(showPassedTrips = !it.showPassedTrips) }
    }

    fun selectStation(stationCode: String) {
        settings.selectedStationCode = stationCode
        settings.widgetStationCode = stationCode
        var destCode = _uiState.value.selectedDestinationCode
        if (destCode.equals(stationCode, ignoreCase = true)) {
            destCode = "THB"
            settings.selectedDestinationCode = destCode
        }
        _uiState.update {
            it.copy(
                selectedStationCode = stationCode,
                selectedDestinationCode = destCode
            )
        }
        recomputeSchedules()
        viewModelScope.launch {
            SerpongWidget.syncAll(getApplication())
        }
    }

    fun selectDestination(destinationCode: String) {
        if (destinationCode.equals(_uiState.value.selectedStationCode, ignoreCase = true)) return
        settings.selectedDestinationCode = destinationCode
        _uiState.update { it.copy(selectedDestinationCode = destinationCode) }
        recomputeSchedules()
    }

    fun selectTargetArrival(time: LocalTime) {
        settings.targetArrivalTime = time
        _uiState.update { it.copy(targetArrivalTime = time) }
        recomputeSchedules()
    }

    fun selectReturnWindow(window: ReturnWindow) {
        settings.returnWindow = window
        _uiState.update { it.copy(selectedReturnWindow = window) }
        recomputeSchedules()
    }

    fun refreshNow() {
        recomputeSchedules()
    }

    fun toggleAutoSync(enabled: Boolean) {
        settings.autoSyncEnabled = enabled
        SyncScheduler.setWeeklySyncEnabled(getApplication(), enabled)
        _uiState.update { it.copy(autoSyncEnabled = enabled) }
        viewModelScope.launch {
            _events.emit(
                if (enabled) "Auto-sync mingguan diaktifkan."
                else "Auto-sync mingguan dinonaktifkan."
            )
        }
    }

    fun toggleGlassTheme(enabled: Boolean) {
        settings.glassThemeEnabled = enabled
        _uiState.update { it.copy(glassTheme = enabled) }
        viewModelScope.launch { SerpongWidget.syncAll(getApplication()) }
    }

    fun updateRemoteUrl(newUrl: String) {
        settings.remoteUrl = newUrl
        _uiState.update { it.copy(remoteUrl = settings.remoteUrl) }
    }

    fun resetRemoteUrl() {
        settings.resetRemoteUrl()
        _uiState.update { it.copy(remoteUrl = settings.remoteUrl) }
    }

    fun syncFromGitHub() {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            when (val result = repository.syncFromRemote(_uiState.value.remoteUrl)) {
                is SyncResult.Updated -> {
                    cachedDocument = repository.loadSchedules()
                    recomputeSchedules()
                    SerpongWidget.syncAll(getApplication())
                    _events.emit("Jadwal diperbarui (${result.totalSchedules} kereta).")
                }
                is SyncResult.AlreadyUpToDate -> {
                    _events.emit("Jadwal sudah versi terbaru.")
                }
                is SyncResult.Error -> {
                    _events.emit(result.message)
                }
            }
            _uiState.update { it.copy(isSyncing = false) }
        }
    }

    private fun loadLocalSchedules() {
        viewModelScope.launch {
            cachedDocument = repository.loadSchedules()
            recomputeSchedules()
        }
    }

    private fun recomputeSchedules() {
        val doc = cachedDocument ?: return
        val current = _uiState.value
        val stationGroup = doc.stationGroup(current.selectedStationCode)
        val homeCode = stationGroup.stationCode
        val workCode = current.selectedDestinationCode
        val plan = TripPlanner.plan(doc, current.mode, homeCode, workCode)
        val recommendations = when (current.mode) {
            TripMode.BERANGKAT -> RecommendationCalculator.recommendMorningDepartures(
                document = doc,
                stationCode = homeCode,
                destinationCode = workCode,
                targetArrival = current.targetArrivalTime
            )
            TripMode.PULANG -> RecommendationCalculator.recommendReturnDepartures(
                document = doc,
                homeCode = homeCode,
                workCode = workCode,
                earliestDeparture = current.selectedReturnWindow.startTime
            )
        }
        val trips = plan?.trips.orEmpty()
        val nowWib = LocalTime.now(ZoneId.of("Asia/Jakarta"))
            .format(DateTimeFormatter.ofPattern("HH:mm"))
        _uiState.update {
            it.copy(
                stations = doc.availableStations(),
                selectedStationCode = homeCode,
                selectedStationName = stationGroup.stationName,
                routePlan = plan?.route,
                trips = trips,
                nextTrip = trips.firstOrNull { trip -> trip.isNext },
                recommendations = recommendations,
                currentTimeText = "$nowWib WIB",
                lastUpdatedText = ScheduleCalculator.formatLastUpdated(doc.lastUpdated),
                isWeekend = ScheduleCalculator.isWeekend()
            )
        }
    }

    private fun startMinuteTicker() {
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                recomputeSchedules()
            }
        }
    }
}
