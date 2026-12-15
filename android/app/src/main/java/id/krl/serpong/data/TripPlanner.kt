package id.krl.serpong.data

import id.krl.serpong.data.model.ScheduleDocument
import id.krl.serpong.data.model.TrainSchedule
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Berangkat = dari stasiun rumah (Serpong/Jurangmangu) menuju stasiun kerja.
 * Pulang    = dari stasiun kerja kembali ke stasiun rumah (arah berlawanan).
 */
enum class TripMode(val label: String) {
    BERANGKAT("Berangkat"),
    PULANG("Pulang");

    fun toggle(): TripMode = if (this == BERANGKAT) PULANG else BERANGKAT
}

/** Satu kereta pada rute perjalanan, dengan jam naik di stasiun awal & tiba di stasiun tujuan. */
data class TripItem(
    val schedule: TrainSchedule,
    val boardingTime: LocalTime,
    val arrivalTime: LocalTime,
    val isPassed: Boolean,
    val isNext: Boolean,
    val minutesUntil: Long,
    val countdownText: String
)

data class TripPlan(
    val mode: TripMode,
    /** Rute dalam urutan perjalanan (stasiun awal -> stasiun tujuan). */
    val route: RoutePlan,
    val trips: List<TripItem>
)

object TripPlanner {

    private val wibZone: ZoneId = ZoneId.of("Asia/Jakarta")
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    /**
     * Data jadwal hanya tersedia untuk stasiun rumah. Untuk perjalanan pulang, jam naik di stasiun
     * kerja diperkirakan = jam kereta melintas di stasiun rumah dikurangi waktu tempuh rute.
     */
    fun plan(
        document: ScheduleDocument,
        mode: TripMode,
        homeCode: String,
        workCode: String,
        now: LocalTime = LocalTime.now(wibZone),
        date: LocalDate = LocalDate.now(wibZone)
    ): TripPlan? {
        val group = document.stationGroup(homeCode)
        val home = group.stationCode
        val route = when (mode) {
            TripMode.BERANGKAT -> GreenLineRoute.resolveRoute(home, workCode)
            TripMode.PULANG -> GreenLineRoute.resolveRoute(workCode, home)
        } ?: return null

        val dayKey = ScheduleCalculator.currentDayKey(date)
        val travel = route.estimatedMinutes
        val serpongIdx = GreenLineRoute.indexOf("SRP")
        val nowMinutes = now.hour * 60 + now.minute

        // Data lama (tanpa asal kereta): kereta yang berawal dari Serpong tidak melewati stasiun kerja
        // yang berada di luar Serpong.
        val skipStartsFromSerpong = mode == TripMode.PULANG &&
            GreenLineRoute.indexOf(route.origin.code) > serpongIdx

        val raw = group.schedules
            .asSequence()
            .filter { it.direction == route.direction && dayKey in it.days }
            .filter { GreenLineRoute.doesTrainReachDestination(it, route.destination.code) }
            .filter { it.origin != null || !(skipStartsFromSerpong && it.startsFromSerpong) }
            // Pulang: kereta harus sudah berjalan dan melewati stasiun kerja (stasiun awal pulang).
            .filter { mode != TripMode.PULANG || GreenLineRoute.doesTrainPassStation(it, route.origin.code) }
            .mapNotNull { schedule ->
                val homeMinutes = runCatching {
                    LocalTime.parse(schedule.departureTime, timeFormatter).let { it.hour * 60 + it.minute }
                }.getOrNull() ?: return@mapNotNull null
                val (boarding, arrival) = when (mode) {
                    TripMode.BERANGKAT -> homeMinutes to homeMinutes + travel.toInt()
                    TripMode.PULANG -> homeMinutes - travel.toInt() to homeMinutes
                }
                if (boarding < 0 || arrival >= 24 * 60) return@mapNotNull null
                Triple(schedule, boarding, arrival)
            }
            .sortedBy { it.second }
            .toList()

        var foundNext = false
        val trips = raw.map { (schedule, boarding, arrival) ->
            val isPassed = boarding < nowMinutes
            val minutesUntil = if (isPassed) -1L else (boarding - nowMinutes).toLong()
            val isNext = !isPassed && !foundNext
            if (isNext) foundNext = true
            TripItem(
                schedule = schedule,
                boardingTime = LocalTime.of(boarding / 60, boarding % 60),
                arrivalTime = LocalTime.of(arrival / 60, arrival % 60),
                isPassed = isPassed,
                isNext = isNext,
                minutesUntil = minutesUntil,
                countdownText = ScheduleCalculator.formatCountdown(minutesUntil, isPassed)
            )
        }
        return TripPlan(mode = mode, route = route, trips = trips)
    }
}
