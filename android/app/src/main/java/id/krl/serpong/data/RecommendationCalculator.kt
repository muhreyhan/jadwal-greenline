package id.krl.serpong.data

import id.krl.serpong.data.model.Direction
import id.krl.serpong.data.model.ScheduleDocument
import id.krl.serpong.data.model.TrainSchedule
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class RecommendationTier(val label: String) {
    OPTIMAL("Rekomendasi Utama"),
    SAFE("Lebih Awal"),
    BACKUP("Cadangan")
}

data class DepartureRecommendation(
    val schedule: TrainSchedule,
    val estimatedArrival: LocalTime,
    val bufferMinutes: Long,
    val tier: RecommendationTier,
    val isPassedToday: Boolean,
    /** Jam naik di stasiun awal (berangkat: stasiun rumah; pulang: stasiun kerja). */
    val boardingTime: LocalTime
)

enum class ReturnWindow(
    val label: String,
    val rangeLabel: String,
    val startTime: LocalTime,
    val sampleDeparture: LocalTime,
    val crowdLabel: String,
    val tip: String
) {
    EARLY_AFTERNOON(
        label = "Sore Awal",
        rangeLabel = "16:00 – 17:30",
        startTime = LocalTime.of(16, 0),
        sampleDeparture = LocalTime.of(16, 30),
        crowdLabel = "Cukup Nyaman",
        tip = "Berangkat sebelum puncak jam pulang kantor, peluang dapat duduk lebih besar."
    ),
    PEAK_EVENING(
        label = "Sore Padat",
        rangeLabel = "17:30 – 19:00",
        startTime = LocalTime.of(17, 30),
        sampleDeparture = LocalTime.of(18, 0),
        crowdLabel = "Padat",
        tip = "Jam sibuk komuter Green Line; kereta datang tiap ±15–20 menit dari Tanah Abang."
    ),
    RELAXED_NIGHT(
        label = "Malam Santai",
        rangeLabel = "19:00 – 21:00",
        startTime = LocalTime.of(19, 0),
        sampleDeparture = LocalTime.of(19, 30),
        crowdLabel = "Lebih Lega",
        tip = "Lebih fleksibel dan nyaman untuk pulang tanpa berdesakan."
    ),
    LATE_NIGHT(
        label = "Malam Akhir",
        rangeLabel = "21:00 – 22:30",
        startTime = LocalTime.of(21, 0),
        sampleDeparture = LocalTime.of(21, 15),
        crowdLabel = "Lega",
        tip = "Perhatikan jadwal kereta terakhir dari Tanah Abang agar tidak tertinggal."
    )
}

object RecommendationCalculator {

    const val DEFAULT_TRAVEL_MINUTES = 40L
    private val wibZone: ZoneId = ZoneId.of("Asia/Jakarta")
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun recommendMorningDepartures(
        document: ScheduleDocument,
        stationCode: String = "SRP",
        destinationCode: String = "THB",
        targetArrival: LocalTime = LocalTime.of(7, 0),
        now: LocalTime = LocalTime.now(wibZone),
        date: LocalDate = LocalDate.now(wibZone),
        travelMinutesOverride: Long? = null
    ): List<DepartureRecommendation> {
        val dayKey = ScheduleCalculator.currentDayKey(date)
        val stationGroup = document.stationGroup(stationCode)
        val route = GreenLineRoute.resolveRoute(stationGroup.stationCode, destinationCode)
        val targetDirection = route?.direction ?: Direction.TANAH_ABANG
        val travelMinutes = travelMinutesOverride
            ?: route?.estimatedMinutes
            ?: stationGroup.travelToTanahAbangMinutes
        val nowTruncated = now.withSecond(0).withNano(0)
        val earliestDeparture = targetArrival.minusMinutes(travelMinutes + 60)
        val latestDeparture = targetArrival.minusMinutes(travelMinutes - 25)

        val candidates = stationGroup.schedules
            .asSequence()
            .filter {
                it.direction == targetDirection &&
                    dayKey in it.days &&
                    GreenLineRoute.doesTrainReachDestination(it, destinationCode)
            }
            .mapNotNull { schedule ->
                runCatching {
                    LocalTime.parse(schedule.departureTime, timeFormatter) to schedule
                }.getOrNull()
            }
            .filter { (dep, _) -> !dep.isBefore(earliestDeparture) && !dep.isAfter(latestDeparture) }
            .sortedBy { it.first }
            .toList()

        if (candidates.isEmpty()) return emptyList()

        // Cari kereta paling akhir yang masih tiba <= targetArrival sebagai Rekomendasi Utama.
        val optimalIndex = candidates.indexOfLast { (dep, _) ->
            !dep.plusMinutes(travelMinutes).isAfter(targetArrival)
        }

        return candidates.mapIndexed { index, (dep, schedule) ->
            val estArrival = dep.plusMinutes(travelMinutes)
            val bufferMinutes = Duration.between(estArrival, targetArrival).toMinutes()
            val tier = when {
                index == optimalIndex -> RecommendationTier.OPTIMAL
                bufferMinutes >= 0 -> RecommendationTier.SAFE
                else -> RecommendationTier.BACKUP
            }
            DepartureRecommendation(
                schedule = schedule,
                estimatedArrival = estArrival,
                bufferMinutes = bufferMinutes,
                tier = tier,
                isPassedToday = dep.isBefore(nowTruncated),
                boardingTime = dep
            )
        }
    }

    /**
     * Rekomendasi pulang: kereta dari stasiun kerja ([workCode]) menuju stasiun rumah ([homeCode])
     * mulai [earliestDeparture]. Kereta pertama setelah jam tersebut menjadi Rekomendasi Utama.
     * [DepartureRecommendation.bufferMinutes] = lama menunggu dari [earliestDeparture].
     */
    fun recommendReturnDepartures(
        document: ScheduleDocument,
        homeCode: String = "SRP",
        workCode: String = "THB",
        earliestDeparture: LocalTime,
        now: LocalTime = LocalTime.now(wibZone),
        date: LocalDate = LocalDate.now(wibZone),
        maxResults: Int = 4
    ): List<DepartureRecommendation> {
        val plan = TripPlanner.plan(document, TripMode.PULANG, homeCode, workCode, now, date)
            ?: return emptyList()
        val nowTruncated = now.withSecond(0).withNano(0)
        return plan.trips
            .filter { !it.boardingTime.isBefore(earliestDeparture) }
            .take(maxResults)
            .mapIndexed { index, trip ->
                DepartureRecommendation(
                    schedule = trip.schedule,
                    estimatedArrival = trip.arrivalTime,
                    bufferMinutes = Duration.between(earliestDeparture, trip.boardingTime).toMinutes(),
                    tier = if (index == 0) RecommendationTier.OPTIMAL else RecommendationTier.BACKUP,
                    isPassedToday = trip.boardingTime.isBefore(nowTruncated),
                    boardingTime = trip.boardingTime
                )
            }
    }

    fun formatTime(time: LocalTime): String = time.format(timeFormatter)
}
