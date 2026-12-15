package id.krl.serpong.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Direction(
    val tabLabel: String,
    val shortLabel: String
) {
    @SerialName("TANAH_ABANG")
    TANAH_ABANG("Tanah Abang", "Tanah Abang"),

    @SerialName("RANGKASBITUNG")
    RANGKASBITUNG("Rangkasbitung", "Rangkasbitung");

    fun toggle(): Direction = when (this) {
        TANAH_ABANG -> RANGKASBITUNG
        RANGKASBITUNG -> TANAH_ABANG
    }
}

@Serializable
data class TrainSchedule(
    @SerialName("train_id")
    val trainId: String,
    val direction: Direction,
    val destination: String,
    @SerialName("departure_time")
    val departureTime: String,
    val days: List<String>,
    @SerialName("starts_from_serpong")
    val startsFromSerpong: Boolean = false,
    /** Kode stasiun asal kereta pada lintas Green Line (format v2); null pada data lama. */
    val origin: String? = null,
    /** Kode stasiun terakhir kereta pada lintas Green Line (format v2); null pada data lama. */
    val terminus: String? = null
)

@Serializable
data class StationScheduleGroup(
    @SerialName("station_code")
    val stationCode: String,
    @SerialName("station_name")
    val stationName: String,
    @SerialName("travel_to_tanah_abang_minutes")
    val travelToTanahAbangMinutes: Long = 40L,
    val schedules: List<TrainSchedule>
)

@Serializable
data class ScheduleDocument(
    @SerialName("schema_version")
    val schemaVersion: Int,
    @SerialName("station_code")
    val stationCode: String,
    @SerialName("station_name")
    val stationName: String,
    @SerialName("last_updated")
    val lastUpdated: String,
    val schedules: List<TrainSchedule>,
    val stations: List<StationScheduleGroup> = emptyList(),
    /** Tanggal mulai berlaku jadwal (Gapeka), format ISO; opsional. */
    @SerialName("valid_from")
    val validFrom: String? = null,
    val source: String? = null
) {
    fun availableStations(): List<StationScheduleGroup> {
        if (stations.isNotEmpty()) return stations
        return listOf(
            StationScheduleGroup(
                stationCode = stationCode,
                stationName = stationName,
                travelToTanahAbangMinutes = 40L,
                schedules = schedules
            )
        )
    }

    fun stationGroup(code: String): StationScheduleGroup {
        val list = availableStations()
        return list.firstOrNull { it.stationCode.equals(code, ignoreCase = true) }
            ?: list.first()
    }
}

data class ScheduleItemState(
    val schedule: TrainSchedule,
    val isPassed: Boolean,
    val isNext: Boolean,
    val minutesUntil: Long,
    val countdownText: String
)

sealed interface SyncResult {
    data class Updated(val lastUpdated: String, val totalSchedules: Int) : SyncResult
    data class AlreadyUpToDate(val lastUpdated: String) : SyncResult
    data class Error(val message: String) : SyncResult
}
