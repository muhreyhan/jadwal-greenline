package id.krl.serpong.data

import id.krl.serpong.data.model.Direction
import id.krl.serpong.data.model.TrainSchedule
import kotlin.math.abs

data class GreenLineStation(
    val code: String,
    val name: String,
    val minutesFromTanahAbang: Long
)

data class RoutePlan(
    val origin: GreenLineStation,
    val destination: GreenLineStation,
    val direction: Direction,
    val stationsPassed: List<GreenLineStation>,
    val estimatedMinutes: Long
)

object GreenLineRoute {

    /**
     * Menit dari Tanah Abang = median selisih jam berangkat pada GAPEKA 2026 (KP DJKA 116/2026),
     * dihitung oleh `scripts/build_schedule.py --print-offsets`. Perbarui bila Gapeka berganti.
     * Jam di stasiun antara bersifat interpolasi pada sumbernya (bukan titik waktu resmi).
     */
    val stations: List<GreenLineStation> = listOf(
        GreenLineStation("THB", "Tanah Abang", 0L),
        GreenLineStation("PLM", "Palmerah", 6L),
        GreenLineStation("KBY", "Kebayoran", 12L),
        GreenLineStation("PDJ", "Pondok Ranji", 20L),
        GreenLineStation("JMG", "Jurangmangu", 23L),
        GreenLineStation("SDM", "Sudimara", 27L),
        GreenLineStation("RWB", "Rawa Buntu", 32L),
        GreenLineStation("SRP", "Serpong", 36L),
        GreenLineStation("CSK", "Cisauk", 41L),
        GreenLineStation("CCY", "Cicayur", 44L),
        GreenLineStation("JTK", "Jatake", 46L),
        GreenLineStation("PRP", "Parung Panjang", 52L),
        GreenLineStation("CJT", "Cilejit", 61L),
        GreenLineStation("DAR", "Daru", 65L),
        GreenLineStation("TEJ", "Tenjo", 70L),
        GreenLineStation("TGS", "Tigaraksa", 74L),
        GreenLineStation("CKY", "Cikoya", 78L),
        GreenLineStation("MJ", "Maja", 83L),
        GreenLineStation("CTR", "Citeras", 92L),
        GreenLineStation("RK", "Rangkasbitung", 104L)
    )

    fun findStation(code: String): GreenLineStation? =
        stations.firstOrNull { it.code.equals(code, ignoreCase = true) }

    fun indexOf(code: String): Int =
        stations.indexOfFirst { it.code.equals(code, ignoreCase = true) }

    fun resolveRoute(originCode: String, destinationCode: String): RoutePlan? {
        val originIdx = indexOf(originCode)
        val destIdx = indexOf(destinationCode)
        if (originIdx < 0 || destIdx < 0 || originIdx == destIdx) return null

        val origin = stations[originIdx]
        val destination = stations[destIdx]
        val direction = if (destIdx < originIdx) {
            Direction.TANAH_ABANG
        } else {
            Direction.RANGKASBITUNG
        }

        val passed = if (destIdx < originIdx) {
            stations.subList(destIdx, originIdx + 1).reversed()
        } else {
            stations.subList(originIdx, destIdx + 1)
        }

        val estimatedMinutes = abs(origin.minutesFromTanahAbang - destination.minutesFromTanahAbang)
        return RoutePlan(
            origin = origin,
            destination = destination,
            direction = direction,
            stationsPassed = passed,
            estimatedMinutes = estimatedMinutes
        )
    }

    fun doesTrainReachDestination(schedule: TrainSchedule, destinationCode: String): Boolean {
        val destIdx = indexOf(destinationCode)
        if (destIdx < 0) return false
        val terminusIdx = schedule.terminus?.let { indexOf(it) }?.takeIf { it >= 0 }
            ?: findTerminusIndex(schedule.destination)
            ?: return true

        return when (schedule.direction) {
            Direction.TANAH_ABANG -> destIdx >= terminusIdx
            Direction.RANGKASBITUNG -> destIdx <= terminusIdx
        }
    }

    /**
     * Apakah kereta ini sudah berjalan dan melewati [stationCode] (yaitu stasiun asalnya tidak
     * berada setelah [stationCode] menurut arah perjalanan). True bila asal kereta tidak diketahui.
     */
    fun doesTrainPassStation(schedule: TrainSchedule, stationCode: String): Boolean {
        val stationIdx = indexOf(stationCode)
        if (stationIdx < 0) return false
        val originIdx = schedule.origin?.let { indexOf(it) }?.takeIf { it >= 0 } ?: return true
        return when (schedule.direction) {
            Direction.TANAH_ABANG -> originIdx >= stationIdx
            Direction.RANGKASBITUNG -> originIdx <= stationIdx
        }
    }

    private fun findTerminusIndex(terminusName: String): Int? {
        val normalized = terminusName.trim().uppercase()
        return stations.indexOfFirst { it.name.uppercase() == normalized }
            .takeIf { it >= 0 }
    }
}
