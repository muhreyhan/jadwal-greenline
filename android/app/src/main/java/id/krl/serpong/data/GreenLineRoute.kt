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

    val stations: List<GreenLineStation> = listOf(
        GreenLineStation("THB", "Tanah Abang", 0L),
        GreenLineStation("PLM", "Palmerah", 6L),
        GreenLineStation("KBY", "Kebayoran", 13L),
        GreenLineStation("PDJ", "Pondok Ranji", 22L),
        GreenLineStation("JMG", "Jurangmangu", 28L),
        GreenLineStation("SDM", "Sudimara", 32L),
        GreenLineStation("RWB", "Rawa Buntu", 36L),
        GreenLineStation("SRP", "Serpong", 40L),
        GreenLineStation("CSK", "Cisauk", 45L),
        GreenLineStation("CCY", "Cicayur", 50L),
        GreenLineStation("PRP", "Parung Panjang", 56L),
        GreenLineStation("CJT", "Cilejit", 64L),
        GreenLineStation("DAR", "Daru", 69L),
        GreenLineStation("TEJ", "Tenjo", 74L),
        GreenLineStation("TGS", "Tigaraksa", 80L),
        GreenLineStation("CKY", "Cikoya", 85L),
        GreenLineStation("MJ", "Maja", 90L),
        GreenLineStation("CTR", "Citeras", 98L),
        GreenLineStation("RK", "Rangkasbitung", 110L)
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
        val terminusIdx = findTerminusIndex(schedule.destination) ?: return true

        return when (schedule.direction) {
            Direction.TANAH_ABANG -> destIdx >= terminusIdx
            Direction.RANGKASBITUNG -> destIdx <= terminusIdx
        }
    }

    private fun findTerminusIndex(terminusName: String): Int? {
        val normalized = terminusName.trim().uppercase()
        return stations.indexOfFirst { it.name.uppercase() == normalized }
            .takeIf { it >= 0 }
    }
}
